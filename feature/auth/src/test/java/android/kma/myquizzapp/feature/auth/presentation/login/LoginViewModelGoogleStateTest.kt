package android.kma.myquizzapp.feature.auth.presentation.login

import android.kma.myquizzapp.core.common.error.AppError
import android.kma.myquizzapp.core.common.model.AuthProvider
import android.kma.myquizzapp.core.common.model.User
import android.kma.myquizzapp.core.common.result.Result
import android.kma.myquizzapp.feature.auth.domain.usecase.EnableGuestModeUseCase
import android.kma.myquizzapp.feature.auth.domain.usecase.LoginUseCase
import android.kma.myquizzapp.feature.auth.domain.usecase.LoginWithGoogleUseCase
import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelGoogleStateTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var loginUseCase: LoginUseCase
    private lateinit var loginWithGoogleUseCase: LoginWithGoogleUseCase
    private lateinit var enableGuestModeUseCase: EnableGuestModeUseCase
    private lateinit var viewModel: LoginViewModel

    private val sampleUser = User(
        id = 1L,
        fullname = "Tester",
        email = "tester@example.com",
        authProvider = AuthProvider.GOOGLE,
        createdAt = "2026-01-01T00:00:00Z",
        updatedAt = "2026-01-01T00:00:00Z",
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        loginUseCase = mockk()
        loginWithGoogleUseCase = mockk()
        enableGuestModeUseCase = mockk(relaxed = true)
        viewModel = LoginViewModel(loginUseCase, loginWithGoogleUseCase, enableGuestModeUseCase)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `GoogleSignInStarted toggles only isGoogleLoading and GoogleSignInEnded clears it`() = runTest(testDispatcher) {
        viewModel.onIntent(LoginIntent.GoogleSignInStarted)
        assertTrue(viewModel.uiState.value.isGoogleLoading)
        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isBusy)

        viewModel.onIntent(LoginIntent.GoogleSignInEnded)
        assertFalse(viewModel.uiState.value.isGoogleLoading)
        assertFalse(viewModel.uiState.value.isBusy)
    }

    @Test
    fun `GoogleTokenReceived success dims and locks screen via isAuthSucceeded and navigates`() = runTest(testDispatcher) {
        coEvery { loginWithGoogleUseCase("valid-token") } returns Result.Success(sampleUser)

        viewModel.effect.test {
            viewModel.onIntent(LoginIntent.GoogleTokenReceived("valid-token"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isGoogleLoading)
            assertFalse(state.isLoading)
            assertTrue(state.isAuthSucceeded)
            assertTrue(state.isBusy)
            assertEquals(LoginEffect.NavigateToHostHome, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `GoogleTokenReceived error clears isGoogleLoading keeps screen interactive and emits message`() = runTest(testDispatcher) {
        coEvery { loginWithGoogleUseCase("valid-token") } returns Result.Error(AppError.Network)

        viewModel.effect.test {
            viewModel.onIntent(LoginIntent.GoogleTokenReceived("valid-token"))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isGoogleLoading)
            assertFalse(state.isAuthSucceeded)
            assertFalse(state.isBusy)
            assertTrue(awaitItem() is LoginEffect.ShowMessage)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Submit success sets isAuthSucceeded and emits NavigateToHostHome`() = runTest(testDispatcher) {
        coEvery { loginUseCase("tester@example.com", "Password123!") } returns Result.Success(sampleUser)

        viewModel.onIntent(LoginIntent.EmailChanged("tester@example.com"))
        viewModel.onIntent(LoginIntent.PasswordChanged("Password123!"))

        viewModel.effect.test {
            viewModel.onIntent(LoginIntent.Submit)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isLoading)
            assertTrue(state.isAuthSucceeded)
            assertTrue(state.isBusy)
            assertEquals(LoginEffect.NavigateToHostHome, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
