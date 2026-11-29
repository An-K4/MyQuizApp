package android.kma.myquizzapp.core.network.security

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.net.URI

/**
 * Enforces HTTPS/WSS transport endpoints across REST, presigned upload, and Socket.IO clients.
 */
internal object TransportSecurityPolicy {

    fun requireSecureApiBaseUrl(url: String, allowCleartext: Boolean = false): String {
        val scheme = parseScheme(url)
        val valid = scheme == "https" || (allowCleartext && scheme == "http")
        require(valid) { "API base URL must use HTTPS (cleartext allowed=$allowCleartext)" }
        return url
    }

    fun requireSecureSocketUrl(url: String, allowCleartext: Boolean = false): String {
        val scheme = parseScheme(url)
        val valid = scheme == "https" || scheme == "wss" ||
            (allowCleartext && (scheme == "http" || scheme == "ws"))
        require(valid) { "Socket URL must use HTTPS/WSS (cleartext allowed=$allowCleartext)" }
        return url
    }

    private fun parseScheme(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (uri.host.isNullOrBlank()) return null
        return uri.scheme?.lowercase()
    }
}

/**
 * Rejects cleartext HTTP requests on OkHttp clients (including presigned upload hosts)
 * whenever [allowCleartext] is false.
 */
internal class HttpsOnlyInterceptor(
    private val allowCleartext: Boolean = false,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!allowCleartext && !request.url.isHttps) {
            throw IOException("Cleartext HTTP request blocked by transport security policy")
        }
        return chain.proceed(request)
    }
}
