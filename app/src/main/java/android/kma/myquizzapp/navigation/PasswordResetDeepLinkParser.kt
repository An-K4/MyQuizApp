package android.kma.myquizzapp.navigation

import android.content.Intent
import java.net.URI

/**
 * Validates incoming password-reset App Link / deep-link intents before entering auth navigation.
 *
 * Accepts only `ACTION_VIEW` intents targeting `https://myquizz.dpdns.org/reset-password` or
 * `https://myquizz.dpdns.org/reset-password/link` with a syntactically safe `token` query value.
 * Never logs the raw URI or token.
 */
internal object PasswordResetDeepLinkParser {
    private const val ALLOWED_SCHEME = "https"
    private const val ALLOWED_HOST = "myquizz.dpdns.org"
    private const val MIN_TOKEN_LENGTH = 8
    private const val MAX_TOKEN_LENGTH = 512
    private val ALLOWED_PATHS = setOf(
        listOf("reset-password"),
        listOf("reset-password", "link"),
    )
    private val TOKEN_PATTERN = Regex("^[A-Za-z0-9._~-]+$")

    fun extractToken(intent: Intent?): String? {
        if (intent == null) return null
        val uri = intent.data ?: return null
        return extractToken(
            action = intent.action,
            scheme = uri.scheme,
            host = uri.host,
            port = uri.port,
            userInfo = uri.userInfo,
            pathSegments = uri.pathSegments,
            token = uri.getQueryParameter("token"),
        )
    }

    internal fun extractTokenFromRawUrl(action: String?, rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        val parsed = runCatching { URI(rawUrl) }.getOrNull() ?: return null
        val segments = parsed.rawPath
            ?.split('/')
            ?.filter { it.isNotEmpty() }
            ?: emptyList()
        val token = extractQueryParam(parsed.rawQuery, "token")
        return extractToken(
            action = action,
            scheme = parsed.scheme,
            host = parsed.host,
            port = parsed.port,
            userInfo = parsed.rawUserInfo,
            pathSegments = segments,
            token = token,
        )
    }

    internal fun extractToken(
        action: String?,
        scheme: String?,
        host: String?,
        port: Int,
        userInfo: String?,
        pathSegments: List<String>?,
        token: String?,
    ): String? {
        if (action != Intent.ACTION_VIEW) return null
        if (!ALLOWED_SCHEME.equals(scheme, ignoreCase = true)) return null
        if (!ALLOWED_HOST.equals(host, ignoreCase = true)) return null
        if (port != -1) return null
        if (!userInfo.isNullOrEmpty()) return null
        if (pathSegments == null || pathSegments !in ALLOWED_PATHS) return null
        if (token.isNullOrEmpty()) return null
        if (token.length !in MIN_TOKEN_LENGTH..MAX_TOKEN_LENGTH) return null
        if (!TOKEN_PATTERN.matches(token)) return null
        return token
    }

    private fun extractQueryParam(rawQuery: String?, name: String): String? {
        if (rawQuery.isNullOrEmpty()) return null
        for (pair in rawQuery.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            if (pair.substring(0, eq) == name) {
                return pair.substring(eq + 1)
            }
        }
        return null
    }
}
