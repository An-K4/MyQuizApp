package android.kma.myquizzapp.core.network.socket

import io.socket.client.Ack
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameSocketClientLifecycleTest {

    private class FakeManagedSocket : ManagedSocket {
        val registeredEvents = mutableListOf<String>()
        var offCount = 0
        var connectCount = 0
        var disconnectCount = 0
        var isConnected = false
        var ackResponder: ((String, Ack) -> Unit)? = null

        override fun on(event: String, listener: (Array<out Any?>) -> Unit) {
            registeredEvents += event
        }

        override fun off() {
            offCount++
        }

        override fun connect() {
            connectCount++
            isConnected = true
        }

        override fun disconnect() {
            disconnectCount++
            isConnected = false
        }

        override fun connected(): Boolean = isConnected

        override fun emit(event: String, payloadJson: String?) = Unit

        override fun emitWithAck(event: String, payloadJson: String, ack: Ack) {
            ackResponder?.invoke(event, ack)
        }
    }

    private class FakeNetworkObserver(private val online: Boolean = true) : SocketNetworkObserver {
        var registerCount = 0
        var unregisterCount = 0

        override fun hasValidatedNetwork(): Boolean = online

        override fun register(onValidatedAvailable: () -> Unit): () -> Unit {
            registerCount++
            return { unregisterCount++ }
        }
    }

    @Test
    fun `cancelling events collector removes listeners disconnects socket and unregisters network callback`() =
        runTest {
            val network = FakeNetworkObserver(online = true)
            val socket = FakeManagedSocket()
            val client = GameSocketClient(
                networkObserver = network,
                mapper = GameEventMapper(Json { ignoreUnknownKeys = true }),
                socketFactory = { _, _ -> socket },
            )

            val job = launch { client.events("test-token").collect { } }
            runCurrent()

            assertEquals(1, network.registerCount)
            assertEquals(1, socket.connectCount)
            assertTrue(socket.registeredEvents.isNotEmpty())

            job.cancel()
            runCurrent()

            assertEquals(1, network.unregisterCount)
            assertEquals(1, socket.offCount)
            assertEquals(1, socket.disconnectCount)
            assertEquals(SocketAckResult.NotConnected, client.emitWithAck("question:answer"))
        }

    @Test
    fun `overlapping collection immediately detaches and disconnects previous socket`() =
        runTest {
            val network = FakeNetworkObserver(online = true)
            val firstSocket = FakeManagedSocket()
            val secondSocket = FakeManagedSocket()
            var created = 0
            val client = GameSocketClient(
                networkObserver = network,
                mapper = GameEventMapper(Json { ignoreUnknownKeys = true }),
                socketFactory = { _, _ -> if (created++ == 0) firstSocket else secondSocket },
            )

            val job1 = launch { client.events("token-1").collect { } }
            runCurrent()
            val job2 = launch { client.events("token-2").collect { } }
            runCurrent()

            assertTrue(firstSocket.offCount >= 1)
            assertTrue(firstSocket.disconnectCount >= 1)

            job1.cancel()
            job2.cancel()
            runCurrent()

            assertEquals(2, network.unregisterCount)
            assertEquals(1, secondSocket.offCount)
            assertEquals(1, secondSocket.disconnectCount)
            assertEquals(SocketAckResult.NotConnected, client.emitWithAck("question:answer"))
        }

    @Test
    fun `emitWithAck returns Payload on ack and Timeout when server does not reply`() =
        runTest {
            val network = FakeNetworkObserver(online = true)
            val socket = FakeManagedSocket().apply {
                ackResponder = { event, ack ->
                    if (event == "lobby:config-update") {
                        ack.call("""{"ok":true}""")
                    }
                }
            }
            val client = GameSocketClient(
                networkObserver = network,
                mapper = GameEventMapper(Json { ignoreUnknownKeys = true }),
                socketFactory = { _, _ -> socket },
            )

            val job = launch { client.events("token-ack").collect { } }
            runCurrent()

            val ok = client.emitWithAck("lobby:config-update", timeoutMs = 500L)
            assertEquals(SocketAckResult.Payload("""{"ok":true}"""), ok)

            val timedOut = client.emitWithAck("question:answer", timeoutMs = 50L)
            assertEquals(SocketAckResult.Timeout, timedOut)

            job.cancel()
            runCurrent()
        }
}
