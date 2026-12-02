package android.kma.myquizzapp.navigation

import android.content.Intent
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

sealed interface AppDeepLink {
    data class ResetPassword(val token: String) : AppDeepLink
    data class JoinRoom(val code: String) : AppDeepLink
    data class QuizDetail(val quizId: Long) : AppDeepLink
    data class QuizPreview(val quizId: Long) : AppDeepLink
    data class Discover(val topic: String? = null) : AppDeepLink
    data class GameHistoryDetail(val sessionId: Long) : AppDeepLink
    data object Library : AppDeepLink
}

/**
 * Strict allowlist parser for incoming `https://myquizz.dpdns.org` App Links.
 *
 * Enforces scheme/host/port/userInfo checks, length cap, path-traversal blocking,
 * HTTP Parameter Pollution (duplicate query key) rejection, exact 6-character room
 * codes for `/join`, and fail-closed `null` for web-only or unknown routes.
 * Never logs raw URIs or tokens.
 */
internal object AppDeepLinkParser {
    private const val ALLOWED_SCHEME = "https"
    private const val ALLOWED_HOST = "myquizz.dpdns.org"
    private const val MAX_URI_LENGTH = 1024
    private const val MIN_TOKEN_LENGTH = 8
    private const val MAX_TOKEN_LENGTH = 512
    private const val MAX_TOPIC_LENGTH = 64

    private val TOKEN_PATTERN = Regex("^[A-Za-z0-9._~-]+$")
    private val ROOM_CODE_PATTERN = Regex("^[A-Za-z0-9]{6}$")
    private val POSITIVE_LONG_PATTERN = Regex("^[1-9][0-9]{0,18}$")

    fun parse(intent: Intent?): AppDeepLink? {
        if (intent == null) return null
        val uriString = intent.dataString ?: return null
        return parseRawUrl(action = intent.action, rawUrl = uriString)
    }

    internal fun parseRawUrl(action: String?, rawUrl: String?): AppDeepLink? {
        if (action != Intent.ACTION_VIEW) return null
        if (rawUrl.isNullOrBlank() || rawUrl.length > MAX_URI_LENGTH) return null
        if (containsControlOrWhitespace(rawUrl)) return null

        val parsed = runCatching { URI(rawUrl) }.getOrNull() ?: return null
        if (!ALLOWED_SCHEME.equals(parsed.scheme, ignoreCase = true)) return null
        if (!ALLOWED_HOST.equals(parsed.host, ignoreCase = true)) return null
        if (parsed.port != -1) return null
        if (!parsed.rawUserInfo.isNullOrEmpty()) return null

        val rawPath = parsed.rawPath ?: return null
        if (hasUnsafePathCharacters(rawPath)) return null

        val segments = rawPath.split('/').filter { it.isNotEmpty() }
        val queryParams = parseStrictQuery(parsed.rawQuery) ?: return null

        return when {
            segments == listOf("reset-password") || segments == listOf("reset-password", "link") -> {
                if (queryParams.keys != setOf("token")) return null
                val token = queryParams["token"] ?: return null
                if (token.length !in MIN_TOKEN_LENGTH..MAX_TOKEN_LENGTH) return null
                if (!TOKEN_PATTERN.matches(token)) return null
                AppDeepLink.ResetPassword(token)
            }

            segments == listOf("join") -> {
                if (queryParams.keys != setOf("code")) return null
                val code = queryParams["code"] ?: return null
                if (!ROOM_CODE_PATTERN.matches(code)) return null
                AppDeepLink.JoinRoom(code.uppercase(Locale.ROOT))
            }

            segments.size == 2 && segments[0] == "quizzes" -> {
                if (queryParams.isNotEmpty()) return null
                val quizId = parsePositiveLong(segments[1]) ?: return null
                AppDeepLink.QuizDetail(quizId)
            }

            segments.size == 3 && segments[0] == "quizzes" && segments[2] == "preview" -> {
                if (queryParams.isNotEmpty()) return null
                val quizId = parsePositiveLong(segments[1]) ?: return null
                AppDeepLink.QuizPreview(quizId)
            }

            segments == listOf("discover") -> {
                if (queryParams.keys.any { it != "topic" }) return null
                val topic = queryParams["topic"]?.let { sanitizeTopic(it) }
                if (queryParams.containsKey("topic") && topic == null) return null
                AppDeepLink.Discover(topic = topic)
            }

            segments.size == 2 && segments[0] == "history" -> {
                if (queryParams.isNotEmpty()) return null
                val sessionId = parsePositiveLong(segments[1]) ?: return null
                AppDeepLink.GameHistoryDetail(sessionId)
            }

            segments == listOf("library") -> {
                if (queryParams.isNotEmpty()) return null
                AppDeepLink.Library
            }

            else -> null
        }
    }

    private fun parsePositiveLong(raw: String): Long? {
        if (!POSITIVE_LONG_PATTERN.matches(raw)) return null
        return raw.toLongOrNull()?.takeIf { it > 0L }
    }

    private fun sanitizeTopic(raw: String): String? {
        val decoded = runCatching {
            URLDecoder.decode(raw, StandardCharsets.UTF_8.name())
        }.getOrNull()?.trim() ?: return null
        if (decoded.isEmpty() || decoded.length > MAX_TOPIC_LENGTH) return null
        if (decoded.any { it.isISOControl() }) return null
        return decoded
    }

    private fun containsControlOrWhitespace(value: String): Boolean =
        value.any { it.isISOControl() || it.isWhitespace() }

    private fun hasUnsafePathCharacters(rawPath: String): Boolean {
        val lower = rawPath.lowercase(Locale.ROOT)
        return lower.contains("..") ||
            lower.contains("%2e") ||
            lower.contains("%2f") ||
            lower.contains('\\') ||
            lower.contains("%5c")
    }

    /**
     * Parses a raw query string while rejecting duplicate keys (HTTP Parameter Pollution)
     * and malformed empty keys.
     */
    private fun parseStrictQuery(rawQuery: String?): Map<String, String>? {
        if (rawQuery.isNullOrEmpty()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) return null
            val eq = pair.indexOf('=')
            if (eq <= 0) return null
            val key = pair.substring(0, eq)
            val value = pair.substring(eq + 1)
            if (result.containsKey(key)) return null
            result[key] = value
        }
        return result
    }
}
