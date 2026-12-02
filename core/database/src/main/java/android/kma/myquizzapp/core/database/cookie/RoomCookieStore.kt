package android.kma.myquizzapp.core.database.cookie

import android.kma.myquizzapp.core.common.cookie.CookieStore
import android.kma.myquizzapp.core.common.cookie.StoredCookie
import android.kma.myquizzapp.core.database.dao.CookieDao
import android.kma.myquizzapp.core.database.entity.CookieEntity
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Room-backed [CookieStore] that encrypts cookie values at rest with AES-256-GCM
 * ([CookieValueCipher]) and caches decrypted values in RAM keyed by `(scopeAad, ciphertext)`
 * so repeated HTTP requests avoid per-request Keystore IPC overhead.
 */
class RoomCookieStore @Inject constructor(
    private val cookieDao: CookieDao,
    private val cipher: CookieValueCipher
) : CookieStore {

    private data class CacheKey(val aad: String, val ciphertext: String)

    private val decryptCache = ConcurrentHashMap<CacheKey, String>()

    override suspend fun loadForHost(host: String): List<StoredCookie> {
        val entities = cookieDao.findByHost(host, System.currentTimeMillis())
        if (entities.isEmpty()) return emptyList()

        val result = ArrayList<StoredCookie>(entities.size)
        val migratedRows = ArrayList<CookieEntity>()

        for (entity in entities) {
            val aad = cookieAad(entity.domain, entity.path, entity.name)
            if (entity.encrypted || cipher.isEncrypted(entity.value)) {
                val key = CacheKey(aad, entity.value)
                val plaintext = decryptCache[key] ?: cipher.decrypt(entity.value, aad)?.also {
                    putCache(key, it)
                }
                if (plaintext == null) {
                    cookieDao.deleteByScope(entity.name, entity.domain, entity.path)
                    continue
                }
                result.add(entity.toStoredCookie(plaintext))
            } else {
                // Lazy in-place migration for v2 plaintext rows: encrypt on first read.
                val encryptedValue = cipher.encrypt(entity.value, aad)
                migratedRows.add(entity.copy(value = encryptedValue, encrypted = true))
                putCache(CacheKey(aad, encryptedValue), entity.value)
                result.add(entity.toStoredCookie(entity.value))
            }
        }

        if (migratedRows.isNotEmpty()) {
            cookieDao.upsertAll(migratedRows)
        }
        return result
    }

    override suspend fun saveAll(host: String, cookies: List<StoredCookie>) {
        val now = System.currentTimeMillis()
        val entities = cookies.map { cookie ->
            val aad = cookieAad(cookie.domain, cookie.path, cookie.name)
            evictScopeFromCache(aad)
            if (cookie.expiresAt <= now) {
                cookie.toEntity(storedValue = "", encrypted = true)
            } else {
                val encryptedValue = cipher.encrypt(cookie.value, aad)
                putCache(CacheKey(aad, encryptedValue), cookie.value)
                cookie.toEntity(storedValue = encryptedValue, encrypted = true)
            }
        }
        cookieDao.applyCookies(host, entities, now)
    }

    override suspend fun clear() {
        decryptCache.clear()
        cookieDao.clear()
    }

    private fun putCache(key: CacheKey, plaintext: String) {
        if (decryptCache.size >= MAX_CACHE_ENTRIES) {
            decryptCache.clear()
        }
        decryptCache[key] = plaintext
    }

    private fun evictScopeFromCache(aad: String) {
        val iterator = decryptCache.keys.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().aad == aad) iterator.remove()
        }
    }

    companion object {
        private const val MAX_CACHE_ENTRIES = 64

        internal fun cookieAad(domain: String, path: String, name: String): String =
            "$domain|$path|$name"
    }
}

private fun StoredCookie.toEntity(storedValue: String, encrypted: Boolean) = CookieEntity(
    name = name,
    domain = domain,
    path = path,
    value = storedValue,
    expiresAt = expiresAt,
    secure = secure,
    httpOnly = httpOnly,
    hostOnly = hostOnly,
    legacy = false,
    encrypted = encrypted
)

private fun CookieEntity.toStoredCookie(plaintextValue: String) = StoredCookie(
    name = name,
    value = plaintextValue,
    domain = domain,
    path = path,
    expiresAt = expiresAt,
    secure = secure,
    httpOnly = httpOnly,
    hostOnly = hostOnly
)
