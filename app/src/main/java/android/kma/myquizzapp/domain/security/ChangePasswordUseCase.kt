package android.kma.myquizzapp.domain.security

import android.kma.myquizzapp.core.common.error.AppError
import android.kma.myquizzapp.core.common.model.AuthProvider
import android.kma.myquizzapp.core.common.model.SessionUserToken
import android.kma.myquizzapp.core.common.model.userOrNull
import android.kma.myquizzapp.core.common.repository.SessionRepository
import android.kma.myquizzapp.core.common.repository.UserRepository
import android.kma.myquizzapp.core.common.result.Result
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class ChangePasswordUseCase @Inject constructor(
    private val users: UserRepository,
    private val session: SessionRepository
) {
    suspend operator fun invoke(
        old: String,
        new: String,
        confirm: String,
        token: SessionUserToken
    ): SecurityMutationResult {
        if (session.captureUserSession() != token) return SecurityMutationResult.SessionChanged
        if (session.state.value.userOrNull?.authProvider == AuthProvider.GOOGLE)
            return SecurityMutationResult.Rejected(AppError.Api("AUTH_GOOGLE_ONLY"))
        if (SecurityValidation.change(old, new, confirm).hasErrors)
            return SecurityMutationResult.Rejected(AppError.Api("VALIDATION_ERROR"))
        val response = users.changePassword(old, new)
        if (session.captureUserSession() != token) return SecurityMutationResult.SessionChanged
        return when (response) {
            // Backend increments session_version and deletes refresh_sessions on password change.
            is Result.Success -> finishLocal(token, completed = true)
            is Result.Error -> when {
                response.error.securitySessionTerminal -> finishLocal(token, completed = false)
                response.error.mutationUncertain -> SecurityMutationResult.Uncertain
                else -> SecurityMutationResult.Rejected(response.error)
            }
        }
    }

    /** Retry only local session cleanup; never resend change-password after a confirmed write. */
    suspend fun finishLocal(
        token: SessionUserToken,
        completed: Boolean = false
    ): SecurityMutationResult = try {
        if (session.clearSession(token)) {
            if (completed) SecurityMutationResult.Completed else SecurityMutationResult.SessionEnded
        } else SecurityMutationResult.SessionChanged
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        SecurityMutationResult.CleanupPending
    }
}
