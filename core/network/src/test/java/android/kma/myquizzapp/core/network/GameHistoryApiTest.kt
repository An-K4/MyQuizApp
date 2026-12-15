package android.kma.myquizzapp.core.network

import android.kma.myquizzapp.core.common.result.Result
import android.kma.myquizzapp.core.network.api.GameApiService
import android.kma.myquizzapp.core.network.di.NetworkModule
import android.kma.myquizzapp.core.network.dto.JoinGameRequestDto
import android.kma.myquizzapp.core.network.result.ResultCallAdapterFactory
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.create

class GameHistoryApiTest {
    private lateinit var server: MockWebServer
    private lateinit var api: GameApiService

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val json = NetworkModule.providePreserveCaseJson()
        api = Retrofit.Builder()
            .baseUrl(server.url("/v1/"))
            .addCallAdapterFactory(ResultCallAdapterFactory(json))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create()
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `guest history sends x-guest-token header query and exposes cursor page`() = runTest {
        server.enqueue(successResponse())

        val result = api.getGameHistory(
            role = "played",
            cursor = "cursor-1",
            limit = 20,
            includeTotal = false,
            guestToken = "guest-session-token-xyz"
        )
        val request = server.takeRequest()

        assertEquals("played", request.requestUrl?.queryParameter("role"))
        assertEquals("cursor-1", request.requestUrl?.queryParameter("cursor"))
        assertEquals("20", request.requestUrl?.queryParameter("limit"))
        assertEquals("false", request.requestUrl?.queryParameter("include_total"))
        assertEquals("guest-session-token-xyz", request.getHeader("x-guest-token"))
        assertNull(request.getHeader("x-guest-id"))
        assertTrue(result is Result.Success)
        result as Result.Success
        assertEquals("next-2", result.page?.nextCursor)
        assertTrue(result.page?.hasMore == true)
    }

    @Test
    fun `account history omits guest header`() = runTest {
        server.enqueue(successResponse())

        api.getGameHistory(role = "hosted")
        val request = server.takeRequest()

        assertEquals("hosted", request.requestUrl?.queryParameter("role"))
        assertNull(request.getHeader("x-guest-token"))
        assertNull(request.getHeader("x-guest-id"))
    }

    @Test
    fun `history detail sends x-guest-token header to both endpoints`() = runTest {
        val guestToken = "guest-session-token-detail"
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """{"success":true,"data":{"summary":{"session":{"id":91,"session_name":"Room","game_mode":"classic","session_status":"finished","total_players":1,"total_questions":1,"config":{}},"quiz":null,"leaderboard":[],"perQuestion":null,"viewer":{"isHost":false,"playerId":5}}}}"""
            )
        )
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """{"success":true,"data":{"review":{"player_score":0,"correct_answers_count":0,"total_questions":1,"answered_count":0,"items":[]}}}"""
            )
        )

        assertTrue(api.getGameHistorySummary(91, guestToken) is Result.Success)
        assertTrue(api.getGameHistoryAnswers(91, guestToken) is Result.Success)

        val summaryRequest = server.takeRequest()
        val answersRequest = server.takeRequest()
        assertEquals("/v1/games/91/summary", summaryRequest.path)
        assertEquals("/v1/games/91/my-answers", answersRequest.path)
        assertEquals(guestToken, summaryRequest.getHeader("x-guest-token"))
        assertEquals(guestToken, answersRequest.getHeader("x-guest-token"))
        assertNull(summaryRequest.getHeader("x-guest-id"))
        assertNull(answersRequest.getHeader("x-guest-id"))
    }

    @Test
    fun `joinRoom sends x-guest-token header and parses guestToken plus player_guest_id`() = runTest {
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """{"success":true,"data":{"player":{"id":12,"player_name":"Khach","player_guest_id":"uuid-generated"},"socketToken":"sock-123","guestToken":"new-guest-token"}}"""
            )
        )

        val result = api.joinRoom(
            sessionCode = "ABC123",
            body = JoinGameRequestDto(playerName = "Khach", playerGuestId = null),
            guestToken = "existing-guest-token"
        )
        val request = server.takeRequest()

        assertEquals("/v1/games/ABC123/join", request.path)
        assertEquals("existing-guest-token", request.getHeader("x-guest-token"))
        assertNull(request.getHeader("x-guest-id"))
        assertTrue(result is Result.Success)
        val data = (result as Result.Success).data.toDomain()
        assertEquals("new-guest-token", data.guestToken)
        assertEquals("uuid-generated", data.player.playerGuestId)
    }

    @Test
    fun `rotateGuestSession and revokeGuestSession send x-guest-token header`() = runTest {
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """{"success":true,"data":{"guestToken":"rotated-token","expiresAt":"2026-12-22T00:00:00Z"}}"""
            )
        )
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """{"success":true,"data":{"revoked":true}}"""
            )
        )

        val rotateResult = api.rotateGuestSession("old-token")
        val revokeResult = api.revokeGuestSession("rotated-token")

        val rotateReq = server.takeRequest()
        val revokeReq = server.takeRequest()
        assertEquals("/v1/games/guest-session/rotate", rotateReq.path)
        assertEquals("old-token", rotateReq.getHeader("x-guest-token"))
        assertEquals("/v1/games/guest-session/revoke", revokeReq.path)
        assertEquals("rotated-token", revokeReq.getHeader("x-guest-token"))
        assertEquals("rotated-token", (rotateResult as Result.Success).data.guestToken)
        assertTrue((revokeResult as Result.Success).data.revoked)
    }

    @Test
    fun `include total requests and exposes the exact count`() = runTest {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""{"success":true,"data":{"sessions":[]},"meta":{"pagination":{"limit":20,"nextCursor":null,"hasMore":false,"total":24}}}""")
        )

        val result = api.getGameHistory(role = "played", includeTotal = true)
        val request = server.takeRequest()

        assertEquals("true", request.requestUrl?.queryParameter("include_total"))
        assertTrue(result is Result.Success)
        result as Result.Success
        assertEquals(24, result.page?.total)
    }

    private fun successResponse() = MockResponse()
        .setHeader("Content-Type", "application/json")
        .setBody(
            """{"success":true,"data":{"sessions":[]},"meta":{"pagination":{"limit":20,"nextCursor":"next-2","hasMore":true}}}"""
        )
}
