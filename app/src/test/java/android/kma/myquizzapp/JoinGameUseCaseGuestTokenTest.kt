package android.kma.myquizzapp

import android.kma.myquizzapp.core.common.error.AppError
import android.kma.myquizzapp.core.common.model.AuthProvider
import android.kma.myquizzapp.core.common.model.CreateGameSessionParams
import android.kma.myquizzapp.core.common.model.CreateGameSessionResult
import android.kma.myquizzapp.core.common.model.GameHistoryItem
import android.kma.myquizzapp.core.common.model.GameHistoryRole
import android.kma.myquizzapp.core.common.model.GameHistorySummary
import android.kma.myquizzapp.core.common.model.GameModeDescriptor
import android.kma.myquizzapp.core.common.model.GameResults
import android.kma.myquizzapp.core.common.model.GameReview
import android.kma.myquizzapp.core.common.model.JoinRoomResult
import android.kma.myquizzapp.core.common.model.JoinedPlayer
import android.kma.myquizzapp.core.common.model.RoomLookup
import android.kma.myquizzapp.core.common.model.SessionSnapshot
import android.kma.myquizzapp.core.common.model.SessionState
import android.kma.myquizzapp.core.common.model.User
import android.kma.myquizzapp.core.common.repository.GameSessionRepository
import android.kma.myquizzapp.core.common.repository.SessionRepository
import android.kma.myquizzapp.core.common.result.Result
import android.kma.myquizzapp.core.datastore.GuestIdentityStore
import android.kma.myquizzapp.feature.lobby.domain.usecase.JoinGameUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JoinGameUseCaseGuestTokenTest {

    private data class RecordedJoinCall(
        val sessionCode: String,
        val playerName: String?,
        val guestId: String?,
        val guestToken: String?
    )

    private class FakeJoinGameRepository(
        private val responder: (Int, RecordedJoinCall) -> Result<JoinRoomResult>
    ) : GameSessionRepository {
        val joinCalls = mutableListOf<RecordedJoinCall>()

        override suspend fun joinRoom(
            sessionCode: String,
            playerName: String?,
            guestId: String?,
            guestToken: String?
        ): Result<JoinRoomResult> {
            val call = RecordedJoinCall(sessionCode, playerName, guestId, guestToken)
            joinCalls += call
            return responder(joinCalls.size, call)
        }

        override suspend fun getGameModes(): Result<List<GameModeDescriptor>> = error("unused")
        override suspend fun createGameSession(params: CreateGameSessionParams): Result<CreateGameSessionResult> =
            error("unused")

        override suspend fun getHostToken(gameId: Long): Result<String> = error("unused")
        override suspend fun lookupRoom(sessionCode: String): Result<RoomLookup> = error("unused")
        override suspend fun getGameHistory(
            role: GameHistoryRole,
            cursor: String?,
            limit: Int,
            guestToken: String?,
            includeTotal: Boolean
        ): Result<List<GameHistoryItem>> = error("unused")

        override suspend fun getGameHistorySummary(gameId: Long, guestToken: String?): Result<GameHistorySummary> =
            error("unused")

        override suspend fun getGameHistoryAnswers(gameId: Long, guestToken: String?): Result<GameReview> =
            error("unused")

        override suspend fun getGameResults(gameId: Long): Result<GameResults> = error("unused")
        override suspend fun getGameReview(gameId: Long, socketToken: String): Result<GameReview> =
            error("unused")
    }

    private fun sessionOf(initial: SessionState): SessionRepository = object : SessionRepository {
        private val flow = MutableStateFlow(initial)
        override val state: StateFlow<SessionState> = flow
        override suspend fun refresh() = Unit
        override fun onAuthenticated(user: User) = Unit
        override fun onSignedOut() = Unit
        override fun snapshot(): SessionSnapshot = SessionSnapshot(flow.value, 1L)
    }

    @Test
    fun `new guest omits guestId and guestToken and persists issued guestToken`() = runTest {
        val guestStore = mockk<GuestIdentityStore>(relaxed = true)
        coEvery { guestStore.getGuestTokenOrNull() } returns null
        val repo = FakeJoinGameRepository { _, _ ->
            Result.Success(
                JoinRoomResult(
                    player = JoinedPlayer(id = 10L, playerName = "Khach", playerGuestId = "uuid-new"),
                    socketToken = "sock-1",
                    guestToken = "issued-guest-token"
                )
            )
        }

        val result = JoinGameUseCase(repo, sessionOf(SessionState.Guest), guestStore)("ABC123", "Khach")

        assertTrue(result is Result.Success)
        assertEquals(1, repo.joinCalls.size)
        assertNull(repo.joinCalls.first().guestId)
        assertNull(repo.joinCalls.first().guestToken)
        coVerify(exactly = 1) { guestStore.saveGuestSession("issued-guest-token", "uuid-new") }
    }

    @Test
    fun `returning guest sends stored guestToken`() = runTest {
        val guestStore = mockk<GuestIdentityStore>(relaxed = true)
        coEvery { guestStore.getGuestTokenOrNull() } returns "stored-guest-token"
        val repo = FakeJoinGameRepository { _, _ ->
            Result.Success(
                JoinRoomResult(
                    player = JoinedPlayer(id = 11L, playerName = "Khach", playerGuestId = "uuid-1"),
                    socketToken = "sock-2",
                    guestToken = "stored-guest-token"
                )
            )
        }

        val result = JoinGameUseCase(repo, sessionOf(SessionState.Guest), guestStore)("ROOM99", "Khach")

        assertTrue(result is Result.Success)
        assertEquals("stored-guest-token", repo.joinCalls.single().guestToken)
        assertNull(repo.joinCalls.single().guestId)
    }

    @Test
    fun `rejected guest token clears local session and retries once as fresh guest`() = runTest {
        val guestStore = mockk<GuestIdentityStore>(relaxed = true)
        coEvery { guestStore.getGuestTokenOrNull() } returns "stale-guest-token"
        val repo = FakeJoinGameRepository { attempt, _ ->
            if (attempt == 1) {
                Result.Error(AppError.Api("GAME_AUTH_REQUIRED"))
            } else {
                Result.Success(
                    JoinRoomResult(
                        player = JoinedPlayer(id = 12L, playerName = "Khach", playerGuestId = "uuid-fresh"),
                        socketToken = "sock-3",
                        guestToken = "fresh-guest-token"
                    )
                )
            }
        }

        val result = JoinGameUseCase(repo, sessionOf(SessionState.Guest), guestStore)("ROOM77", "Khach")

        assertTrue(result is Result.Success)
        assertEquals(2, repo.joinCalls.size)
        assertEquals("stale-guest-token", repo.joinCalls[0].guestToken)
        assertNull(repo.joinCalls[1].guestToken)
        assertNull(repo.joinCalls[1].guestId)
        coVerify(exactly = 1) { guestStore.clearGuestSession() }
        coVerify(exactly = 1) { guestStore.saveGuestSession("fresh-guest-token", "uuid-fresh") }
    }

    @Test
    fun `logged in user omits guest identity and guest token`() = runTest {
        val guestStore = mockk<GuestIdentityStore>(relaxed = true)
        val user = User(
            id = 5L,
            fullname = "Host User",
            email = "host@example.com",
            authProvider = AuthProvider.LOCAL,
            createdAt = "2026-01-01T00:00:00Z",
            updatedAt = "2026-01-01T00:00:00Z"
        )
        val repo = FakeJoinGameRepository { _, _ ->
            Result.Success(
                JoinRoomResult(
                    player = JoinedPlayer(id = 20L, playerName = "Host User"),
                    socketToken = "sock-user",
                    guestToken = null
                )
            )
        }

        val result = JoinGameUseCase(repo, sessionOf(SessionState.LoggedIn(user)), guestStore)("ROOM01")

        assertTrue(result is Result.Success)
        val call = repo.joinCalls.single()
        assertNull(call.playerName)
        assertNull(call.guestId)
        assertNull(call.guestToken)
        coVerify(exactly = 0) { guestStore.saveGuestSession(any(), any()) }
    }
}
