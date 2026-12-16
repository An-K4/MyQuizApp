package android.kma.myquizzapp.domain.activity

import android.kma.myquizzapp.core.common.error.AppError
import android.kma.myquizzapp.core.common.model.GameHistoryItem
import android.kma.myquizzapp.core.common.model.GameHistoryRole
import android.kma.myquizzapp.core.common.model.SessionState
import android.kma.myquizzapp.core.common.repository.GameSessionRepository
import android.kma.myquizzapp.core.common.result.PageInfo
import android.kma.myquizzapp.core.common.result.Result
import android.kma.myquizzapp.core.datastore.GuestIdentityStore
import javax.inject.Inject

/**
 * Nạp một trang lịch sử theo đúng danh tính hiện tại.
 *
 * Guest chưa có `guestToken` (hoặc token đã hết hạn/bị thu hồi `GAME_AUTH_REQUIRED`):
 * dọn token cục bộ và trả trang rỗng, không hiện lỗi đòi đăng nhập.
 * User đăng nhập không gửi guest token vì cookie luôn thắng ở backend.
 */
class LoadGameHistoryUseCase @Inject constructor(
    private val repository: GameSessionRepository,
    private val guestIdentityStore: GuestIdentityStore
) {
    suspend operator fun invoke(
        role: GameHistoryRole,
        cursor: String?,
        session: SessionState,
        limit: Int = 20,
        includeTotal: Boolean = false
    ): Result<List<GameHistoryItem>> {
        val guestToken = when (session) {
            is SessionState.LoggedIn -> null
            SessionState.Guest -> guestIdentityStore.getGuestTokenOrNull()
                ?: return emptyPage()

            SessionState.Unknown -> return Result.Error(
                AppError.Unknown(IllegalStateException("Session is not resolved"))
            )
        }
        val result = repository.getGameHistory(
            role = role,
            cursor = cursor,
            limit = limit,
            guestToken = guestToken,
            includeTotal = includeTotal
        )
        if (session == SessionState.Guest && result is Result.Error && result.error == GUEST_AUTH_REQUIRED) {
            guestIdentityStore.clearGuestSession()
            return emptyPage()
        }
        return result
    }

    private fun emptyPage(): Result.Success<List<GameHistoryItem>> =
        Result.Success(emptyList(), PageInfo(nextCursor = null, hasMore = false))

    private companion object {
        val GUEST_AUTH_REQUIRED = AppError.Api("GAME_AUTH_REQUIRED")
    }
}
