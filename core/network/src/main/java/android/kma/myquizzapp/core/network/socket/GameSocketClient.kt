package android.kma.myquizzapp.core.network.socket

import android.content.Context
import android.kma.myquizzapp.core.common.model.DisconnectReason
import android.kma.myquizzapp.core.common.model.GameEvent
import android.kma.myquizzapp.core.network.BuildConfig
import android.kma.myquizzapp.core.network.security.TransportSecurityPolicy
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import io.socket.client.Ack
import io.socket.client.IO
import io.socket.client.Socket
import io.socket.engineio.client.transports.WebSocket
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlin.coroutines.resume

/**
 * Bọc socket.io-client cho namespace `/game` thành một Flow.
 *
 * KHÔNG đánh @Singleton: mỗi chỗ inject nhận một instance riêng, nhờ vậy
 * HostGameSocketRepositoryImpl và PlayerGameSocketRepositoryImpl không dùng chung
 * một kết nối. Điều này quan trọng vì token socket của host và của player khác
 * nhau (role khác nhau trong JWT) và một thiết bị hoàn toàn có thể vừa host vừa
 * chơi khi test.
 *
 * Vòng đời: socket được tạo khi [events] bắt đầu được collect và bị hủy trong
 * awaitClose khi collector dừng (ViewModel clear / screen rời khỏi backstack). Không
 * có socket nào tồn tại ngoài vòng đời của Flow.
 */
internal interface ManagedSocket {
    fun on(event: String, listener: (Array<out Any?>) -> Unit)
    fun off()
    fun connect()
    fun disconnect()
    fun connected(): Boolean
    fun emit(event: String, payloadJson: String?)
    fun emitWithAck(event: String, payloadJson: String, ack: Ack)
}

internal interface SocketNetworkObserver {
    fun hasValidatedNetwork(): Boolean
    fun register(onValidatedAvailable: () -> Unit): () -> Unit
}

private class SocketIoManagedSocket(private val delegate: Socket) : ManagedSocket {
    override fun on(event: String, listener: (Array<out Any?>) -> Unit) {
        delegate.on(event) { args -> listener(args) }
    }

    override fun off() {
        delegate.off()
    }

    override fun connect() {
        delegate.connect()
    }

    override fun disconnect() {
        delegate.disconnect()
    }

    override fun connected(): Boolean = delegate.connected()

    override fun emit(event: String, payloadJson: String?) {
        if (payloadJson == null) delegate.emit(event) else delegate.emit(event, JSONObject(payloadJson))
    }

    override fun emitWithAck(event: String, payloadJson: String, ack: Ack) {
        delegate.emit(event, arrayOf<Any>(JSONObject(payloadJson)), ack)
    }
}

private class AndroidSocketNetworkObserver(
    private val connectivityManager: ConnectivityManager,
) : SocketNetworkObserver {
    override fun hasValidatedNetwork(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    override fun register(onValidatedAvailable: () -> Unit): () -> Unit {
        val networkValidated = AtomicBoolean(hasValidatedNetwork())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities
            ) {
                val isValidated =
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                val wasValidated = networkValidated.getAndSet(isValidated)
                if (isValidated && !wasValidated) {
                    onValidatedAvailable()
                }
            }

            override fun onLost(network: Network) {
                networkValidated.set(hasValidatedNetwork())
            }

            override fun onUnavailable() {
                networkValidated.set(false)
            }
        }
        val registered = runCatching {
            connectivityManager.registerDefaultNetworkCallback(callback)
        }.onFailure {
            Timber.w("Không thể theo dõi trạng thái mạng; dùng retry của Socket.IO")
        }.isSuccess
        return {
            if (registered) {
                runCatching { connectivityManager.unregisterNetworkCallback(callback) }
            }
        }
    }
}

class GameSocketClient internal constructor(
    private val networkObserver: SocketNetworkObserver,
    private val mapper: GameEventMapper,
    private val socketFactory: (String, IO.Options) -> ManagedSocket,
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        mapper: GameEventMapper,
    ) : this(
        networkObserver = AndroidSocketNetworkObserver(
            checkNotNull(context.getSystemService(ConnectivityManager::class.java))
        ),
        mapper = mapper,
        socketFactory = { url, options -> SocketIoManagedSocket(IO.socket(url, options)) },
    )

    /**
     * Socket đang sống của lần collect hiện tại, dùng cho [emit].
     *
     * Dùng AtomicReference vì callback của socket.io chạy trên thread riêng của nó,
     * còn [emit] được gọi từ coroutine của ViewModel.
     */
    private val socketRef = AtomicReference<ManagedSocket?>(null)

    /**
     * Mở kết nối và phát event. Cold flow — mỗi lần collect là một kết nối mới.
     *
     * Lưu ý: flow này KHÔNG tự emit `lobby:join`. Việc join là quyết định của tầng
     * trên (sau khi nhận [GameEvent.Connected]), vì khi reconnect ta cần join lại
     * nhưng có thể với token đã được làm mới.
     *
     * @param socketToken JWT lấy từ REST (host: GET /games/{id}/host-token). Gửi qua
     *   `auth.token` của handshake — đúng chỗ socket.middleware.ts đọc.
     */
    fun events(socketToken: String): Flow<GameEvent> = callbackFlow {
        val options = IO.Options().apply {
            // Chỉ WebSocket: bỏ qua bước polling upgrade cho nhanh và tránh rắc rối
            // sticky-session nếu sau này backend chạy nhiều instance.
            transports = arrayOf(WebSocket.NAME)
            auth = mapOf(AUTH_TOKEN_KEY to socketToken)
            // forceNew: không dùng lại Manager đang cache theo URL, nếu không thì host
            // và player trên cùng máy sẽ vô tình dùng chung kết nối và token đầu tiên.
            forceNew = true
            reconnection = true
            reconnectionAttempts = RECONNECT_ATTEMPTS
            reconnectionDelay = RECONNECT_DELAY_MS
        }

        val secureSocketBase = TransportSecurityPolicy.requireSecureSocketUrl(BuildConfig.SOCKET_URL)
        val socket = socketFactory(secureSocketBase + GameSocketEvents.NAMESPACE, options)
        val connectErrorCount = AtomicInteger(0)
        socketRef.getAndSet(socket)?.let { previous ->
            if (previous !== socket) {
                previous.off()
                previous.disconnect()
            }
        }

        socket.on(Socket.EVENT_CONNECT) {
            connectErrorCount.set(0)
            Timber.d("Socket /game connected")
            trySend(GameEvent.Connected)
        }

        socket.on(Socket.EVENT_DISCONNECT) { args ->
            val raw = args.firstOrNull() as? String
            Timber.w("Socket /game disconnected")
            trySend(GameEvent.Disconnected(raw.toDisconnectReason()))
        }

        socket.on(Socket.EVENT_CONNECT_ERROR) { args ->
            val raw = args.firstOrNull()
            val code = raw.toHandshakeErrorCode()
            val attempt = connectErrorCount.incrementAndGet()
            // Handshake errors may contain credentials or server payloads; never log them.
            Timber.e("Socket /game connect_error #%d", attempt)
            val emittedCode = if (
                code == GameEventMapper.CODE_CONNECT_FAILED &&
                attempt >= RECONNECT_ATTEMPTS
            ) {
                CODE_RECONNECT_EXHAUSTED
            } else {
                code
            }
            trySend(GameEvent.Failed(event = Socket.EVENT_CONNECT_ERROR, code = emittedCode))
        }

        GameSocketEvents.SERVER_EVENTS.forEach { name ->
            socket.on(name) { args ->
                trySend(mapper.map(name, args.firstOrNull()))
            }
        }

        val unregisterNetwork = networkObserver.register {
            if (!socket.connected()) {
                connectErrorCount.set(0)
                Timber.d("Mạng đã sẵn sàng; kết nối lại socket /game")
                socket.connect()
            }
        }

        if (networkObserver.hasValidatedNetwork()) {
            socket.connect()
        } else {
            Timber.d("Chờ mạng được xác thực trước khi kết nối socket /game")
        }

        awaitClose {
            Timber.d("Dóng socket /game")
            unregisterNetwork()
            socket.off()
            socket.disconnect()
            socketRef.compareAndSet(socket, null)
        }
    }

    /**
     * Gửi một event lên server. Bỏ qua có log nếu chưa có kết nối — không throw, vì
     * nhấn nút khi mạng vừa rụng là chuyện bình thường, không phải lỗi lập trình.
     */
    fun emit(event: String, payload: JSONObject? = null) {
        emitJson(event, payload?.toString())
    }

    fun emitJson(event: String, payloadJson: String? = null) {
        val socket = socketRef.get()
        if (socket == null) {
            Timber.w("Bỏ qua emit %s: chưa có socket", event)
            return
        }
        socket.emit(event, payloadJson)
    }

    /**
     * Gửi event CÓ ack và chờ server trả lời.
     *
     * Chỉ `lobby:config-update` và `question:answer` có ack ở backend; các lệnh
     * điều khiển trận (`game:start`...) là fire-and-forget nên dùng [emit].
     *
     * Bắt buộc có timeout: nếu mạng rụng đúng lúc emit, socket.io không gọi ack và
     * cũng không báo lỗi — không có timeout thì coroutine treo vĩnh viễn và nút
     * đang "đang lưu..." không bao giờ trở lại. Hết hạn → [SocketAckResult.Timeout],
     * không throw.
     *
     * Lưu ý: hết hạn chờ KHÔNG có nghĩa là server chưa xử lý. Patch vẫn có thể đã
     * được áp dụng — tầng trên nên lấy lại sự thật từ `lobby:updated` thay vì
     * giả định thất bại rồi gửi lại.
     */
    suspend fun emitWithAck(
        event: String,
        payload: JSONObject? = null,
        timeoutMs: Long = ACK_TIMEOUT_MS
    ): SocketAckResult = emitJsonWithAck(
        event = event,
        payloadJson = payload?.toString() ?: "{}",
        timeoutMs = timeoutMs
    )

    suspend fun emitJsonWithAck(
        event: String,
        payloadJson: String = "{}",
        timeoutMs: Long = ACK_TIMEOUT_MS
    ): SocketAckResult {
        val socket = socketRef.get()
        if (socket == null) {
            Timber.w("Bỏ qua emit %s: chưa có socket", event)
            return SocketAckResult.NotConnected
        }

        val result = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<SocketAckResult> { continuation ->
                socket.emitWithAck(event, payloadJson, Ack { ackArgs ->
                    val raw = ackArgs?.firstOrNull()?.toString().orEmpty()
                    // Callback của socket.io chạy trên thread riêng: nếu coroutine đã
                    // bị hủy (rời màn hình) thì resume sẽ ném IllegalStateException.
                    if (continuation.isActive) {
                        continuation.resume(SocketAckResult.Payload(raw))
                    }
                })
            }
        }

        if (result == null) {
            Timber.w("Ack %s không về sau %d ms", event, timeoutMs)
        }
        return result ?: SocketAckResult.Timeout
    }

    /** Ngắt kết nối chủ động (rời lobby) mà không cần hủy Flow. */
    fun disconnect() {
        socketRef.get()?.disconnect()
    }

    private fun String?.toDisconnectReason(): DisconnectReason = when (this) {
        // Server chủ động đá (token sai, phòng đóng...): socket.io sẽ KHÔNG tự
        // reconnect. Tầng trên phải điều hướng ra ngoài thay vì chờ vô vọng.
        REASON_SERVER_DISCONNECT -> DisconnectReason.SERVER_DISCONNECT
        REASON_CLIENT_DISCONNECT -> DisconnectReason.CLIENT
        else -> DisconnectReason.TRANSPORT
    }

    /**
     * Lấy error code từ lần handshake thất bại.
     *
     * socket.middleware.ts gọi `next(new Error(CODE))` nên thông điệp thường chính
     * là error code (VD GAME_TOKEN_INVALID). Nhưng client Java có thể đưa về
     * exception của tầng transport (mất mạng, DNS...) — khi đó chuỗi không phải
     * code, ta trả code riêng của client để không giả mạo vocabulary backend.
     */
    private fun Any?.toHandshakeErrorCode(): String {
        val text = when (this) {
            null -> null
            is String -> this
            is Throwable -> message
            else -> toString()
        }?.trim()
        return if (!text.isNullOrEmpty() && text.matches(ERROR_CODE_PATTERN)) {
            text
        } else {
            GameEventMapper.CODE_CONNECT_FAILED
        }
    }

    private companion object {
        const val AUTH_TOKEN_KEY = "token"
        const val RECONNECT_ATTEMPTS = 5
        const val RECONNECT_DELAY_MS = 1_000L
        const val CODE_RECONNECT_EXHAUSTED = "CLIENT_RECONNECT_EXHAUSTED"

        /**
         * Hạn chờ ack. Để 5s: dài hơn một vòng round-trip 3G tệ (~1-2s) nhưng
         * vẫn đủ ngắn để host không tưởng app treo rồi bấm lại liên tục.
         */
        const val ACK_TIMEOUT_MS = 5_000L

        /** Chuỗi reason do socket.io đặt ra, không phải do backend. */
        const val REASON_SERVER_DISCONNECT = "io server disconnect"
        const val REASON_CLIENT_DISCONNECT = "io client disconnect"

        /** Error code của dự án luôn là SCREAMING_SNAKE_CASE. */
        val ERROR_CODE_PATTERN = Regex("^[A-Z][A-Z0-9_]*$")
    }
}
