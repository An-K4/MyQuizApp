package android.kma.myquizzapp.feature.auth.presentation.login

import android.os.Bundle
import androidx.credentials.CustomCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleCredentialParsingTest {

    @Test
    fun `extractGoogleIdTokenValue parses CustomCredential for standard and SIWG types`() {
        val oneTapToken = extractGoogleIdTokenValue(
            type = GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
            directToken = null,
            isCustomCredential = true,
            parseCustomCredential = { "one-tap-token" }
        )
        val siwgToken = extractGoogleIdTokenValue(
            type = GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL,
            directToken = null,
            isCustomCredential = true,
            parseCustomCredential = { "siwg-token" }
        )

        assertEquals("one-tap-token", oneTapToken)
        assertEquals("siwg-token", siwgToken)
    }

    @Test
    fun `extractGoogleIdToken returns null for non-Google CustomCredential and malformed payloads`() {
        val nonGoogle = CustomCredential("custom.type", Bundle())
        assertNull(extractGoogleIdToken(nonGoogle))

        val brokenParse = extractGoogleIdTokenValue(
            type = GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL,
            directToken = null,
            isCustomCredential = true,
            parseCustomCredential = { error("malformed bundle") }
        )
        assertNull(brokenParse)
    }

    @Test
    fun `sanitizeCredentialDiag keeps diagnostic code and redacts emails and long tokens`() {
        val raw = "[16] Cannot find matching credential for user@example.com token=abcdefghijklmnopqrstuvwxyz0123456789"
        val cleaned = sanitizeCredentialDiag(raw)

        assertTrue(cleaned.contains("[16]"))
        assertTrue(cleaned.contains("<redacted-email>"))
        assertTrue(cleaned.contains("<redacted-token>"))
        assertFalse(cleaned.contains("user@example.com"))
        assertFalse(cleaned.contains("abcdefghijklmnopqrstuvwxyz0123456789"))
    }

    @Test
    fun `googleCancellationMessage distinguishes timeout from immediate cancellation`() {
        val fastCancel = googleCancellationMessage(elapsedMs = 1_200L)
        val timeoutCancel = googleCancellationMessage(elapsedMs = GOOGLE_SIGN_IN_TIMEOUT_HINT_MS)

        assertTrue(fastCancel.contains("mạng yếu"))
        assertTrue(timeoutCancel.contains("quá thời gian"))
    }

    @Test
    fun `LoginUiState isBusy reflects loading googleLoading and authSucceeded flags`() {
        assertFalse(LoginUiState().isBusy)
        assertTrue(LoginUiState(isLoading = true).isBusy)
        assertTrue(LoginUiState(isGoogleLoading = true).isBusy)
        assertTrue(LoginUiState(isAuthSucceeded = true).isBusy)
    }
}
