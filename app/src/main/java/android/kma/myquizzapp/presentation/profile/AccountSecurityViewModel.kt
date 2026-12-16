package android.kma.myquizzapp.presentation.profile

import android.kma.myquizzapp.core.common.error.toUserMessage
import android.kma.myquizzapp.core.common.model.SessionUserToken
import android.kma.myquizzapp.domain.security.ChangePasswordUseCase
import android.kma.myquizzapp.domain.security.DeactivateAccountUseCase
import android.kma.myquizzapp.domain.security.ObserveSecurityAccountUseCase
import android.kma.myquizzapp.domain.security.PasswordErrors
import android.kma.myquizzapp.domain.security.SecurityMutationResult
import android.kma.myquizzapp.domain.security.SecurityValidation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Presentation orchestrates intents/state/effects only; all repository access stays in use cases. */
@HiltViewModel
class AccountSecurityViewModel @Inject constructor(
    private val observeAccount: ObserveSecurityAccountUseCase,
    private val changePassword: ChangePasswordUseCase,
    private val deactivateAccount: DeactivateAccountUseCase
) : ViewModel() {
    private val state = MutableStateFlow(AccountSecurityUiState(account = observeAccount.current()))
    val uiState = state.asStateFlow()
    private val effects = Channel<AccountSecurityEffect>(Channel.BUFFERED)
    val effect = effects.receiveAsFlow()
    private var cleanupToken: SessionUserToken? = null
    private var cleanupAction: SecurityAction? = null

    init {
        viewModelScope.launch {
            observeAccount().collect { account ->
                val before = state.value
                if (before.cleanupPending && !account.loading && account.token == null) {
                    state.update { it.copy(account = account) }
                } else if (before.account.token != account.token) {
                    // Erase secrets immediately; let the guarded use case classify an in-flight result.
                    state.value = AccountSecurityUiState(account = account, busy = before.busy)
                    if (before.busy == null && !account.loading && account.token == null)
                        effects.send(AccountSecurityEffect.SessionEnded("Phiên đăng nhập đã kết thúc"))
                } else state.update { it.copy(account = account) }
            }
        }
    }

    fun onIntent(intent: AccountSecurityIntent) {
        val current = observeAccount.current()
        if (current.token != state.value.account.token) {
            state.value = AccountSecurityUiState(account = current, busy = state.value.busy)
        }
        when (intent) {
            is AccountSecurityIntent.OldPassword -> edit {
                copy(
                    oldPassword = intent.value,
                    passwordErrors = PasswordErrors(),
                    message = null
                )
            }

            is AccountSecurityIntent.NewPassword -> edit {
                copy(
                    newPassword = intent.value,
                    passwordErrors = PasswordErrors(),
                    message = null
                )
            }

            is AccountSecurityIntent.ConfirmPassword -> edit {
                copy(
                    confirmPassword = intent.value,
                    passwordErrors = PasswordErrors(),
                    message = null
                )
            }

            is AccountSecurityIntent.DeactivationPassword -> if (state.value.canEdit && state.value.showConfirmation) {
                state.update {
                    it.copy(
                        deactivationPassword = intent.value,
                        deactivationError = null,
                        message = null
                    )
                }
            }

            AccountSecurityIntent.ChangePassword -> submitPassword()
            AccountSecurityIntent.RequestDeactivation -> requestDeactivation()
            AccountSecurityIntent.CancelDeactivation -> if (state.value.busy == null) state.update {
                it.copy(
                    showConfirmation = false,
                    deactivationPassword = "",
                    deactivationError = null
                )
            }

            AccountSecurityIntent.ConfirmDeactivation -> submitDeactivation()
            AccountSecurityIntent.RetryLocalCleanup -> retryCleanup()
            AccountSecurityIntent.Back -> if (state.value.busy == null && !state.value.cleanupPending) {
                eraseSecrets()
                viewModelScope.launch { effects.send(AccountSecurityEffect.Back) }
            }
        }
    }

    private fun edit(change: AccountSecurityUiState.() -> AccountSecurityUiState) {
        if (state.value.canEdit && !state.value.showConfirmation) state.update { it.change() }
    }

    private fun submitPassword() {
        val s = state.value
        val token = s.account.token ?: return
        if (!s.canEdit || s.showConfirmation) return
        val errors = SecurityValidation.change(s.oldPassword, s.newPassword, s.confirmPassword)
        state.update { it.copy(passwordErrors = errors, message = null) }
        if (errors.hasErrors) return
        state.update { it.copy(busy = SecurityAction.CHANGE_PASSWORD) }
        viewModelScope.launch {
            handle(
                changePassword(s.oldPassword, s.newPassword, s.confirmPassword, token),
                SecurityAction.CHANGE_PASSWORD,
                token
            )
        }
    }

    private fun requestDeactivation() {
        if (!state.value.canEdit) return
        state.update { it.copy(deactivationError = null, showConfirmation = true, message = null) }
    }

    private fun submitDeactivation() {
        val s = state.value
        val token = s.account.token ?: return
        if (!s.canEdit || !s.showConfirmation) return
        val error = SecurityValidation.deactivate(s.deactivationPassword)
        if (error != null) {
            state.update { it.copy(deactivationError = error) }
            return
        }
        state.update {
            it.copy(
                busy = SecurityAction.DEACTIVATE,
                deactivationError = null,
                message = null
            )
        }
        viewModelScope.launch {
            handle(
                deactivateAccount(s.deactivationPassword, true, token),
                SecurityAction.DEACTIVATE,
                token
            )
        }
    }

    private fun retryCleanup() {
        val token = cleanupToken ?: return
        val action = cleanupAction ?: SecurityAction.DEACTIVATE
        if (!state.value.cleanupPending || state.value.busy != null) return
        state.update { it.copy(busy = action) }
        viewModelScope.launch {
            val result = when (action) {
                SecurityAction.CHANGE_PASSWORD -> changePassword.finishLocal(token, completed = true)
                SecurityAction.DEACTIVATE -> deactivateAccount.finishLocal(token)
            }
            handle(result, action, token)
        }
    }

    private suspend fun handle(
        result: SecurityMutationResult,
        action: SecurityAction,
        token: SessionUserToken
    ) {
        when (result) {
            SecurityMutationResult.Completed -> {
                eraseSecrets()
                cleanupToken = null
                cleanupAction = null
                if (action == SecurityAction.CHANGE_PASSWORD) {
                    if (observeAccount.current().token == null) effects.send(
                        AccountSecurityEffect.SessionEnded(
                            "Đã đổi mật khẩu. Vui lòng đăng nhập lại bằng mật khẩu mới."
                        )
                    )
                } else if (observeAccount.current().token == null) effects.send(
                    AccountSecurityEffect.SessionEnded("Tài khoản đã được vô hiệu hóa")
                )
            }

            SecurityMutationResult.SessionEnded -> {
                eraseSecrets()
                cleanupToken = null
                cleanupAction = null
                if (observeAccount.current().token == null) effects.send(
                    AccountSecurityEffect.SessionEnded(
                        "Phiên đăng nhập đã kết thúc"
                    )
                )
            }

            SecurityMutationResult.SessionChanged -> {
                cleanupToken = null
                cleanupAction = null
                state.value = AccountSecurityUiState(account = observeAccount.current())
                if (observeAccount.current().token == null) effects.send(
                    AccountSecurityEffect.SessionEnded(
                        "Phiên đăng nhập đã kết thúc"
                    )
                )
                else effects.send(AccountSecurityEffect.Message("Phiên đăng nhập đã thay đổi. Kết quả cũ không được áp dụng."))
            }

            SecurityMutationResult.Uncertain -> {
                eraseSecrets()
                state.update {
                    it.copy(
                        uncertain = action,
                        message = "Chưa xác định được kết quả. Ứng dụng không tự gửi lại thao tác. Hãy quay lại và kiểm tra bằng đăng nhập trước khi thử tiếp."
                    )
                }
            }

            SecurityMutationResult.CleanupPending -> {
                eraseSecrets()
                if (observeAccount.current().token != null) {
                    cleanupToken = null
                    cleanupAction = null
                    state.value = AccountSecurityUiState(account = observeAccount.current())
                    effects.send(AccountSecurityEffect.Message("Phiên đăng nhập đã thay đổi. Kết quả cũ không được áp dụng."))
                    return
                }
                cleanupToken = token
                cleanupAction = action
                val pendingMessage = if (action == SecurityAction.CHANGE_PASSWORD) {
                    "Đã đổi mật khẩu nhưng chưa dọn được phiên trên thiết bị. Nút bên dưới chỉ dọn phiên, không gửi lại yêu cầu đổi mật khẩu."
                } else {
                    "Cần dọn phiên trên thiết bị. Nút bên dưới chỉ dọn phiên, không gửi lại yêu cầu vô hiệu hóa."
                }
                state.update {
                    it.copy(
                        account = observeAccount.current(),
                        cleanupPending = true,
                        message = pendingMessage
                    )
                }
            }

            is SecurityMutationResult.Rejected -> state.update {
                if (action == SecurityAction.DEACTIVATE) {
                    it.copy(
                        busy = null,
                        deactivationError = result.error.toUserMessage(),
                        message = null
                    )
                } else it.copy(busy = null, message = result.error.toUserMessage())
            }
        }
    }

    private fun eraseSecrets() {
        state.update {
            it.copy(
                oldPassword = "",
                newPassword = "",
                confirmPassword = "",
                deactivationPassword = "",
                busy = null,
                showConfirmation = false
            )
        }
    }

    override fun onCleared() {
        eraseSecrets()
        cleanupToken = null
        cleanupAction = null
        super.onCleared()
    }
}
