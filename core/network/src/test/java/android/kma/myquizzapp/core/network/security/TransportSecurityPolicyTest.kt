package android.kma.myquizzapp.core.network.security

import android.kma.myquizzapp.core.network.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class TransportSecurityPolicyTest {

    @Test
    fun `production BuildConfig URLs satisfy HTTPS and WSS transport policy`() {
        assertEquals(
            BuildConfig.BASE_URL,
            TransportSecurityPolicy.requireSecureApiBaseUrl(BuildConfig.BASE_URL, allowCleartext = false),
        )
        assertEquals(
            BuildConfig.SOCKET_URL,
            TransportSecurityPolicy.requireSecureSocketUrl(BuildConfig.SOCKET_URL, allowCleartext = false),
        )
    }

    @Test
    fun `rejects cleartext API and socket URLs when cleartext is disabled`() {
        assertThrows(IllegalArgumentException::class.java) {
            TransportSecurityPolicy.requireSecureApiBaseUrl("http://api.myquizz.dpdns.org/v1/", allowCleartext = false)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TransportSecurityPolicy.requireSecureSocketUrl("http://api.myquizz.dpdns.org", allowCleartext = false)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TransportSecurityPolicy.requireSecureSocketUrl("ws://api.myquizz.dpdns.org", allowCleartext = false)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TransportSecurityPolicy.requireSecureApiBaseUrl("", allowCleartext = false)
        }
    }

    @Test
    fun `accepts wss socket URL and allows cleartext only when explicitly opted in`() {
        assertEquals(
            "wss://api.myquizz.dpdns.org",
            TransportSecurityPolicy.requireSecureSocketUrl("wss://api.myquizz.dpdns.org", allowCleartext = false),
        )
        assertEquals(
            "http://10.0.2.2:3000/v1/",
            TransportSecurityPolicy.requireSecureApiBaseUrl("http://10.0.2.2:3000/v1/", allowCleartext = true),
        )
    }

    @Test
    fun `HttpsOnlyInterceptor blocks cleartext HTTP requests on release stack`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("ok"))
        server.start()
        try {
            val client = OkHttpClient.Builder()
                .addInterceptor(HttpsOnlyInterceptor(allowCleartext = false))
                .build()
            val request = Request.Builder().url(server.url("/v1/health")).build()

            assertThrows(IOException::class.java) {
                client.newCall(request).execute()
            }
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }
}
