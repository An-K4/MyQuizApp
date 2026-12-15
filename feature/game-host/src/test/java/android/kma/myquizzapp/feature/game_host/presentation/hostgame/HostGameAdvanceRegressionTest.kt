package android.kma.myquizzapp.feature.game_host.presentation.hostgame

import android.kma.myquizzapp.core.common.model.GamePhase
import android.kma.myquizzapp.core.common.model.Pacing
import android.kma.myquizzapp.core.common.model.SessionStatus
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Phase-1 red reproduction test for BUG-REG-03B:
 * Backend `onNext` rejects any phase other than `question_active` or `showing_results`
 * with 400 VALIDATION_ERROR, so Host UI must not allow `canAdvance` during QUESTION_LOCKED.
 */
class HostGameAdvanceRegressionTest {

    @Test
    fun `BUG-REG-03B canAdvance must be false during QUESTION_LOCKED`() {
        val state = HostGameUiState(
            connection = HostGameConnection.CONNECTED,
            isStateSynchronized = true,
            sessionStatus = SessionStatus.ACTIVE,
            pacing = Pacing.HOST,
            autoAdvance = false,
            phase = GamePhase.QUESTION_LOCKED
        )

        assertFalse(
            "Backend game:next only accepts question_active or showing_results; QUESTION_LOCKED returns 400 VALIDATION_ERROR",
            state.canAdvance
        )
    }
}
