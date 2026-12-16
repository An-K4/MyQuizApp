package android.kma.myquizzapp.feature.lobby.domain.usecase

import android.kma.myquizzapp.core.common.error.AppError
import android.kma.myquizzapp.core.common.model.JoinRoomResult
import android.kma.myquizzapp.core.common.model.SessionState
import android.kma.myquizzapp.core.common.repository.GameSessionRepository
import android.kma.myquizzapp.core.common.repository.SessionRepository
import android.kma.myquizzapp.core.common.result.Result
import android.kma.myquizzapp.core.datastore.GuestIdentityStore
import javax.inject.Inject

/**
 * Vào phòng bằng mã — gồm toàn bộ phần "ta là ai" ở một chỗ.
 *
 * Theo hợp đồng T09 / PR #25 backend:
 * 1. Đã đăng nhập: KHÔNG gửi gì trong body, không gửi header khách; backend lấy từ cookie.
 * 2. Khách đã có `guestToken`: gửi qua header `x-guest-token` (không gửi `player_guest_id` lệch).
 *    Nếu token hết hạn / bị thu hồi (`401 GAME_AUTH_REQUIRED` hoặc `403 GAME_FORBIDDEN`), xóa phiên
 *    khách cũ và tự động thử lại 1 lần như khách mới để lấy `guestToken` mới.
 * 3. Khách mới (chưa có `guestToken`): gửi tên, để trống `player_guest_id` để backend tự sinh UUID
 *    kèm `guestToken` mới rồi lưu mã hóa qua [GuestIdentityStore.saveGuestSession].
 */
class JoinGameUseCase @Inject constructor(
    private val gameSessionRepository: GameSessionRepository,
    private val session: SessionRepository,
    private val guestIdentityStore: GuestIdentityStore
) {

    /**
     * @param sessionCode mã phòng người dùng nhập.
     * @param nickname chỉ dùng khi là khách. Người đã đăng nhập truyền null.
     */
    suspend operator fun invoke(
        sessionCode: String,
        nickname: String? = null
    ): Result<JoinRoomResult> = when (resolveSession()) {
        is SessionState.LoggedIn -> gameSessionRepository.joinRoom(sessionCode)

        is SessionState.Guest -> {
            val guestName = requireNotNull(nickname?.trim()?.takeIf { it.isNotEmpty() }) {
                "Khách phải có nickname trước khi join — UI cần validate bằng NicknameValidator"
            }
            joinAsGuest(sessionCode, guestName)
        }

        is SessionState.Unknown -> Result.Error(AppError.Network)
    }

    private suspend fun joinAsGuest(
        sessionCode: String,
        guestName: String
    ): Result<JoinRoomResult> {
        val existingToken = guestIdentityStore.getGuestTokenOrNull()
        val initialResult = gameSessionRepository.joinRoom(
            sessionCode = sessionCode,
            playerName = guestName,
            guestId = null,
            guestToken = existingToken
        )

        val finalResult = if (existingToken != null && initialResult.isGuestSessionRejected()) {
            guestIdentityStore.clearGuestSession()
            gameSessionRepository.joinRoom(
                sessionCode = sessionCode,
                playerName = guestName,
                guestId = null,
                guestToken = null
            )
        } else {
            initialResult
        }

        if (finalResult is Result.Success) {
            finalResult.data.guestToken?.takeIf { it.isNotBlank() }?.let { issuedToken ->
                guestIdentityStore.saveGuestSession(
                    guestToken = issuedToken,
                    guestId = finalResult.data.player.playerGuestId
                )
            }
        }
        return finalResult
    }

    private fun Result<JoinRoomResult>.isGuestSessionRejected(): Boolean =
        this is Result.Error && (error == GUEST_AUTH_REQUIRED || error == GUEST_FORBIDDEN)

    private suspend fun resolveSession(): SessionState {
        val current = session.state.value
        if (current !is SessionState.Unknown) return current
        session.refresh()
        return session.state.value
    }

    private companion object {
        val GUEST_AUTH_REQUIRED = AppError.Api("GAME_AUTH_REQUIRED")
        val GUEST_FORBIDDEN = AppError.Api("GAME_FORBIDDEN")
    }
}
