package android.kma.myquizzapp.feature.leaderboard.domain

import android.kma.myquizzapp.core.common.error.AppError
import android.kma.myquizzapp.core.common.model.GameHistorySummary
import android.kma.myquizzapp.core.common.model.SessionState
import android.kma.myquizzapp.core.common.repository.GameSessionRepository
import android.kma.myquizzapp.core.common.result.Result
import android.kma.myquizzapp.core.datastore.GuestIdentityStore
import javax.inject.Inject

/** Tải tổng quan một trận cũ bằng cookie user hoặc `guestToken` đã lưu. */
class LoadGameHistorySummaryUseCase @Inject constructor(
    private val repository: GameSessionRepository,
    private val guestIdentityStore: GuestIdentityStore
) {
    suspend operator fun invoke(gameId: Long, session: SessionState): Result<GameHistorySummary> {
        val guestToken = when (session) {
            is SessionState.LoggedIn -> null
            SessionState.Guest -> guestIdentityStore.getGuestTokenOrNull()
                ?: return Result.Error(AppError.Unknown(IllegalStateException("Guest token is missing")))

            SessionState.Unknown -> return Result.Error(
                AppError.Unknown(IllegalStateException("Session is not resolved"))
            )
        }
        val result = repository.getGameHistorySummary(gameId, guestToken)
        if (session == SessionState.Guest && result is Result.Error && result.error == GUEST_AUTH_REQUIRED) {
            guestIdentityStore.clearGuestSession()
        }
        return result
    }

    private companion object {
        val GUEST_AUTH_REQUIRED = AppError.Api("GAME_AUTH_REQUIRED")
    }
}
