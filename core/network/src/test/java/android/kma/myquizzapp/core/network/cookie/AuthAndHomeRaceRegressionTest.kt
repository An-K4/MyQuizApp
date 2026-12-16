package android.kma.myquizzapp.core.network.cookie

import android.kma.myquizzapp.core.common.cookie.CookieStore
import android.kma.myquizzapp.core.common.cookie.StoredCookie
import android.kma.myquizzapp.core.common.error.AppError
import android.kma.myquizzapp.core.common.result.Result
import android.kma.myquizzapp.core.network.api.AuthApiService
import android.kma.myquizzapp.core.network.api.GameApiService
import android.kma.myquizzapp.core.network.api.QuizApiService
import android.kma.myquizzapp.core.network.api.UserApiService
import android.kma.myquizzapp.core.network.di.NetworkModule
import android.kma.myquizzapp.core.network.result.ResultCallAdapterFactory
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Lazy
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.create
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Phase-1 red reproduction tests for post-optimization regressions:
 * - BUG-REG-02: Parallel Splash GET /users/me (401 -> epoch retire) breaks Home GET /quizzes/home as AppError.Network.
 * - BUG-REG-04B: Guest without refreshToken hitting 401 still invokes POST /auth/refresh, and 429 RATE_LIMITED
 *   from /auth/refresh is misclassified as AppError.Network.
 */
class AuthAndHomeRaceRegressionTest {

    private lateinit var server: MockWebServer
    private lateinit var cookieStore: RegressionCookieStore
    private lateinit var lifecycle: CredentialLifecycle
    private lateinit var client: OkHttpClient
    private lateinit var authApi: AuthApiService
    private lateinit var userApi: UserApiService
    private lateinit var quizApi: QuizApiService
    private lateinit var gameApi: GameApiService

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        cookieStore = RegressionCookieStore()
        lifecycle = CredentialLifecycle(cookieStore)

        val authenticator = TokenAuthenticator(Lazy { authApi }, lifecycle)
        client = OkHttpClient.Builder()
            .cookieJar(CookieJar.NO_COOKIES)
            .authenticator(authenticator)
            .addInterceptor(CredentialStampInterceptor(lifecycle))
            .addNetworkInterceptor(CredentialCookieInterceptor(lifecycle))
            .build()

        val snakeJson = NetworkModule.provideJson()
        val snakeRetrofit = Retrofit.Builder()
            .baseUrl(server.url("/v1/"))
            .client(client)
            .addCallAdapterFactory(ResultCallAdapterFactory(snakeJson))
            .addConverterFactory(snakeJson.asConverterFactory("application/json".toMediaType()))
            .build()

        val preserveJson = NetworkModule.providePreserveCaseJson()
        val preserveRetrofit = Retrofit.Builder()
            .baseUrl(server.url("/v1/"))
            .client(client)
            .addCallAdapterFactory(ResultCallAdapterFactory(preserveJson))
            .addConverterFactory(preserveJson.asConverterFactory("application/json".toMediaType()))
            .build()

        authApi = snakeRetrofit.create()
        userApi = snakeRetrofit.create()
        quizApi = snakeRetrofit.create()
        gameApi = preserveRetrofit.create()
    }

    @After
    fun tearDown() {
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
        server.shutdown()
    }

    @Test
    fun `BUG-REG-02 guest home feed must not fail as network error when parallel users me retires epoch`() =
        runBlocking {
            val homeEnteredServer = CountDownLatch(1)
            val epochRetired = CountDownLatch(1)
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                    "/v1/quizzes/home" -> {
                        homeEnteredServer.countDown()
                        // Hold /quizzes/home until /users/me -> /auth/refresh finishes retiring epoch 0 -> 1.
                        check(epochRetired.await(5, TimeUnit.SECONDS))
                        MockResponse()
                            .setResponseCode(200)
                            .setHeader("Content-Type", "application/json")
                            .setBody("""{"success":true,"data":{"sections":[]},"error":null,"meta":null}""")
                    }

                    "/v1/users/me" -> {
                        check(homeEnteredServer.await(5, TimeUnit.SECONDS))
                        errorResponse(401, "AUTH_TOKEN_MISSING")
                    }

                    "/v1/auth/refresh" -> errorResponse(400, "AUTH_REFRESH_INVALID")
                    else -> MockResponse().setResponseCode(404)
                }
            }

            val homeDeferred = async { quizApi.getHomeContent() }
            val meDeferred = async {
                val res = userApi.getMe()
                epochRetired.countDown()
                res
            }

            meDeferred.await()
            val homeResult = homeDeferred.await()

            assertTrue(
                "Expected GET /quizzes/home to succeed when parallel guest /users/me retires epoch, but got $homeResult",
                homeResult is Result.Success
            )
        }

    @Test
    fun `BUG-REG-02 guest home feed stamped before epoch retirement succeeds cleanly`() =
        runBlocking {
            val epoch0 = lifecycle.current()
            val version0 = checkNotNull(lifecycle.refreshVersion(epoch0))
            lifecycle.retireAfterTerminal(epoch0)

            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"success":true,"data":{"sections":[]},"error":null,"meta":null}""")
            )

            // Simulate request already tagged with CredentialEpoch(0) by CredentialStampInterceptor
            // before retiring epoch 0 -> 1 completed.
            val req = okhttp3.Request.Builder()
                .url(server.url("/v1/quizzes/home"))
                .tag(CredentialEpoch::class.java, epoch0)
                .tag(RefreshVersion::class.java, version0)
                .tag(AutoStampedEpoch::class.java, AutoStampedEpoch)
                .build()

            val response = client.newCall(req).execute()
            assertEquals(200, response.code)
        }

    @Test
    fun `BUG-REG-04B guest without refresh cookie hitting 401 does not call auth refresh`() =
        runBlocking {
            server.enqueue(errorResponse(401, "GAME_AUTH_REQUIRED"))
            server.enqueue(errorResponse(400, "AUTH_REFRESH_INVALID"))

            val result = gameApi.getGameHistory(role = "played", guestToken = "guest-token-1")

            assertEquals(Result.Error(AppError.Api("GAME_AUTH_REQUIRED")), result)
            assertEquals(
                "Guest without refreshToken cookie must not spend authRateLimiter quota on POST /auth/refresh",
                1,
                server.requestCount
            )
        }

    @Test
    fun `BUG-REG-04B rate limited auth refresh must not be reported as network error`() =
        runBlocking {
            seedSession(server.hostName)
            server.enqueue(errorResponse(401, "AUTH_TOKEN_INVALID"))
            server.enqueue(errorResponse(429, "RATE_LIMITED"))

            val result = gameApi.getGameHistory(role = "played")

            assertEquals(
                "429 RATE_LIMITED during refresh must surface as RATE_LIMITED, never AppError.Network",
                Result.Error(AppError.Api("RATE_LIMITED")),
                result
            )
        }

    private suspend fun seedSession(host: String) {
        val expires = System.currentTimeMillis() + 3_600_000
        cookieStore.saveAll(
            host,
            listOf(
                StoredCookie("accessToken", "expired-access", host, "/", expires, secure = false, httpOnly = true),
                StoredCookie("refreshToken", "valid-refresh", host, "/", expires, secure = false, httpOnly = true),
            )
        )
    }

    private fun errorResponse(status: Int, code: String) = MockResponse()
        .setResponseCode(status)
        .setHeader("Content-Type", "application/json")
        .setBody("""{"success":false,"data":null,"error":{"code":"$code"},"meta":null}""")

    private class RegressionCookieStore : CookieStore {
        private val map = ConcurrentHashMap<String, StoredCookie>()
        override suspend fun loadForHost(host: String): List<StoredCookie> =
            map.values.filter { it.domain == host && it.expiresAt > System.currentTimeMillis() }

        override suspend fun saveAll(host: String, cookies: List<StoredCookie>) {
            cookies.forEach { map["$host|${it.name}"] = it }
        }

        override suspend fun clear() {
            map.clear()
        }
    }
}
