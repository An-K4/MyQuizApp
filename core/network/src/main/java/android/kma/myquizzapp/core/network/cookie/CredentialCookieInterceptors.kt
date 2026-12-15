package android.kma.myquizzapp.core.network.cookie

import android.kma.myquizzapp.core.common.cookie.StoredCookie
import okhttp3.Cookie
import okhttp3.Interceptor
import okhttp3.Response
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject

internal object AutoStampedEpoch

/** Stamps the original call once; retry and redirect requests retain the tag. */
class CredentialStampInterceptor @Inject constructor(
    private val lifecycle: CredentialLifecycle
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val explicitEpoch = request.tag(CredentialEpoch::class.java)
        val stamp = explicitEpoch ?: lifecycle.current()
        val version = request.tag(RefreshVersion::class.java) ?: lifecycle.refreshVersion(stamp)
            ?: throw IOException("Credential lifetime retired")
        val builder = request.newBuilder()
            .tag(CredentialEpoch::class.java, stamp)
            .tag(RefreshVersion::class.java, version)
        if (explicitEpoch == null && request.tag(AutoStampedEpoch::class.java) == null) {
            builder.tag(AutoStampedEpoch::class.java, AutoStampedEpoch)
        }
        return chain.proceed(builder.build())
    }
}

/**
 * Request-aware cookie I/O for an authenticated client using NO_COOKIES.
 * Must not be installed on public or raw-upload clients.
 */
class CredentialCookieInterceptor @Inject constructor(
    private val lifecycle: CredentialLifecycle
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val epoch = original.tag(CredentialEpoch::class.java)
            ?: throw IOException("Missing credential lifetime")
        // Unrelated requests cannot refresh an empty/incomplete login lifetime.
        val path = original.url.encodedPath
        val authOperation = path.endsWith("/auth/login") || path.endsWith("/auth/register") ||
            path.endsWith("/auth/google/one-tap") || path.endsWith("/auth/logout")
        var effectiveEpoch = epoch
        var stored = lifecycle.load(effectiveEpoch, original.url.host, allowPending = authOperation)
        if (stored == null && original.tag(AutoStampedEpoch::class.java) != null && !authOperation) {
            val latestEpoch = lifecycle.current()
            val latestStored = lifecycle.load(latestEpoch, original.url.host, allowPending = false)
            // Only rebind an auto-stamped request when the latest lifetime is a confirmed empty guest
            // (never when storage is blocked or an authenticated login/session exists).
            if (latestStored != null && latestStored.isEmpty()) {
                effectiveEpoch = latestEpoch
                stored = latestStored
            }
        }
        val availableCookies = stored ?: run {
            Timber.w("CredentialCookieInterceptor: abort before send (reason=load_unavailable, authOp=%b)", authOperation)
            throw IOException("Credential lifetime unavailable")
        }
        val cookies = availableCookies.map { it.toCookie() }
            .filter { it.expiresAt > System.currentTimeMillis() && it.matches(original.url) }
            .sortedByDescending { it.path.length }
        val request = original.newBuilder().removeHeader("Cookie").apply {
            if (cookies.isNotEmpty()) header("Cookie", cookies.joinToString("; ") { "${it.name}=${it.value}" })
        }.build()
        val response = chain.proceed(request)
        val received = Cookie.parseAll(request.url, response.headers).map { it.toStoredCookie() }
        if (received.isNotEmpty()) {
            if (!lifecycle.save(effectiveEpoch, request.url.host, received)) {
                Timber.w(
                    "CredentialCookieInterceptor: abort after response (reason=save_retired, httpCode=%d, setCookieCount=%d)",
                    response.code,
                    received.size
                )
                response.close()
                throw IOException("Credential lifetime retired")
            }
        } else if (cookies.isNotEmpty() && !lifecycle.isCurrent(effectiveEpoch)) {
            Timber.w(
                "CredentialCookieInterceptor: abort after response (reason=auth_session_retired, httpCode=%d)",
                response.code
            )
            response.close()
            throw IOException("Credential lifetime retired")
        }
        return response
    }
}

private fun Cookie.toStoredCookie() =
    StoredCookie(name, value, domain, path, expiresAt, secure, httpOnly, hostOnly)

internal fun StoredCookie.toCookie(): Cookie = Cookie.Builder()
    .name(name).value(value).path(path).expiresAt(expiresAt)
    .apply {
        if (hostOnly) hostOnlyDomain(domain) else domain(domain)
        if (secure) secure()
        if (httpOnly) httpOnly()
    }.build()
