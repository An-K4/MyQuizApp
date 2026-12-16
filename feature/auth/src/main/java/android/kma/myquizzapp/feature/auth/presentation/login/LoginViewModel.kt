package android.kma.myquizzapp.feature.auth.presentation.login

import android.kma.myquizzapp.core.common.error.toUserMessage
import android.kma.myquizzapp.core.common.result.Result
import android.kma.myquizzapp.core.common.validator.EmailValidator
import android.kma.myquizzapp.core.common.validator.PasswordValidator
import android.kma.myquizzapp.core.common.validator.ValidationResult
import android.kma.myquizzapp.feature.auth.domain.usecase.EnableGuestModeUseCase
import android.kma.myquizzapp.feature.auth.domain.usecase.LoginUseCase
import android.kma.myquizzapp.feature.auth.domain.usecase.LoginWithGoogleUseCase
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

/**
 * ViewModel cho Login screen (MVI pattern).
 *
 * UiState/Intent/Effect được tách thành file riêng (LoginUiState.kt, LoginIntent.kt,
 * LoginEffect.kt) theo cùng convention với home/search/quiz-manage.
 */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val loginWithGoogleUseCase: LoginWithGoogleUseCase,
    private val enableGuestModeUseCase: EnableGuestModeUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState = _uiState.asStateFlow()

    // One-shot events → Channel, KHÔNG StateFlow (xem phần giải thích MVI ở trên)
    private val _effect = Channel<LoginEffect>(Channel.BUFFERED)
    val effect = _effect.receiveAsFlow()

    fun onIntent(intent: LoginIntent) {
        when (intent) {
            is LoginIntent.EmailChanged -> _uiState.update {
                it.copy(
                    email = intent.value,
                    emailError = null
                )
            }

            is LoginIntent.PasswordChanged -> _uiState.update {
                it.copy(
                    password = intent.value,
                    passwordError = null
                )
            }

            LoginIntent.Submit -> submit()
            LoginIntent.GoogleSignInStarted -> _uiState.update {
                if (it.isBusy) it else it.copy(isGoogleLoading = true)
            }
            LoginIntent.GoogleSignInEnded -> _uiState.update {
                it.copy(isGoogleLoading = false)
            }
            LoginIntent.PlayAsGuest -> playAsGuest()
            is LoginIntent.GoogleTokenReceived -> loginWithGoogle(intent.idToken)
            LoginIntent.GoToForgotPassword -> viewModelScope.launch { _effect.send(LoginEffect.NavigateToForgotPassword) }
        }
    }

    private fun submit() {
        val s = uiState.value
        if (s.isBusy) return
        // Validate client-side TRƯỚC — tiết kiệm 1 round-trip; server vẫn validate lại
        // (server-authoritative), nên rule ở đây chỉ để UX, khớp auth.schema.ts.
        val emailResult = EmailValidator.validate(s.email.trim())
        val passwordResult = PasswordValidator.validate(s.password)

        if (emailResult is ValidationResult.Error) {
            _uiState.update { it.copy(emailError = emailResult.message) }
        }
        if (passwordResult is ValidationResult.Error) {
            _uiState.update { it.copy(passwordError = passwordResult.message) }
        }
        if (emailResult is ValidationResult.Error || passwordResult is ValidationResult.Error) {
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val result = loginUseCase(s.email.trim(), s.password)
            when (result) {
                is Result.Success -> {
                    _uiState.update { it.copy(isLoading = false, isAuthSucceeded = true) }
                    _effect.send(LoginEffect.NavigateToHostHome)
                }
                is Result.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _effect.send(LoginEffect.ShowMessage(result.error.toUserMessage()))
                }
            }
        }
    }

    private fun loginWithGoogle(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGoogleLoading = true) }
            val result = loginWithGoogleUseCase(idToken)
            when (result) {
                is Result.Success -> {
                    _uiState.update { it.copy(isGoogleLoading = false, isAuthSucceeded = true) }
                    _effect.send(LoginEffect.NavigateToHostHome)
                }
                is Result.Error -> {
                    _uiState.update { it.copy(isGoogleLoading = false) }
                    _effect.send(LoginEffect.ShowMessage(result.error.toUserMessage()))
                }
            }
        }
    }

    private fun playAsGuest() {
        if (uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthSucceeded = true) }
            enableGuestModeUseCase()
            _effect.send(LoginEffect.NavigateToGuestHome)
        }
    }
}
