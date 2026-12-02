package android.kma.myquizzapp.core.database.cookie

import android.kma.myquizzapp.core.common.cookie.StoredCookie
import android.kma.myquizzapp.core.database.dao.CookieDao
import android.kma.myquizzapp.core.database.entity.CookieEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class RoomCookieStoreEncryptionTest {

    private fun createTestKey(): SecretKey =
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun aesGcmCipherUsesRandomizedIvAndBindsAadScope() {
        val key = createTestKey()
        val cipher = AesGcmCookieCipher { key }
        val aad = "api.example.test|/|access_token"

        val first = cipher.encrypt("synthetic-session-value", aad)
        val second = cipher.encrypt("synthetic-session-value", aad)

        assertTrue(cipher.isEncrypted(first))
        assertNotEquals(first, second)
        assertEquals("synthetic-session-value", cipher.decrypt(first, aad))
        assertEquals("synthetic-session-value", cipher.decrypt(second, aad))
        // Swapping domain/name AAD must fail GCM tag verification.
        assertNull(cipher.decrypt(first, "evil.example.test|/|access_token"))
        assertNull(cipher.decrypt("enc:v1:not-valid-base64!!!", aad))
        assertNull(cipher.decrypt("plaintext-value", aad))
    }

    @Test
    fun saveAllPersistsCiphertextOnlyAndCachesDecryptionAcrossReads() = runBlocking {
        val dao = InMemoryCookieDao()
        val key = createTestKey()
        val countingCipher = CountingCipher(AesGcmCookieCipher { key })
        val store = RoomCookieStore(dao, countingCipher)
        val expiry = System.currentTimeMillis() + 60_000L

        store.saveAll(
            "myquizz.dpdns.org",
            listOf(
                StoredCookie("access_token", "synthetic-jwt-123", "myquizz.dpdns.org", "/", expiry, true, true, true)
            )
        )

        val storedRow = dao.allRows().single()
        assertTrue(storedRow.encrypted)
        assertTrue(storedRow.value.startsWith(AesGcmCookieCipher.ENCRYPTED_PREFIX))
        assertFalse(storedRow.value.contains("synthetic-jwt-123"))

        // First load hits the in-memory cache populated by saveAll (0 decrypt calls).
        val loaded1 = store.loadForHost("myquizz.dpdns.org").single()
        val loaded2 = store.loadForHost("myquizz.dpdns.org").single()
        assertEquals("synthetic-jwt-123", loaded1.value)
        assertEquals("synthetic-jwt-123", loaded2.value)
        assertEquals(0, countingCipher.decryptCalls)

        // Fresh store instance decrypts once from Room, then serves subsequent reads from RAM cache.
        val coldStore = RoomCookieStore(dao, countingCipher)
        assertEquals("synthetic-jwt-123", coldStore.loadForHost("myquizz.dpdns.org").single().value)
        assertEquals("synthetic-jwt-123", coldStore.loadForHost("myquizz.dpdns.org").single().value)
        assertEquals(1, countingCipher.decryptCalls)

        // Logout clears both DB and RAM cache.
        coldStore.clear()
        assertTrue(dao.allRows().isEmpty())
    }

    @Test
    fun legacyPlaintextRowIsReEncryptedInPlaceOnFirstRead() = runBlocking {
        val dao = InMemoryCookieDao()
        val expiry = System.currentTimeMillis() + 60_000L
        dao.upsertAll(
            listOf(
                CookieEntity(
                    name = "refresh_token",
                    domain = "myquizz.dpdns.org",
                    path = "/",
                    value = "legacy-plaintext-cookie",
                    expiresAt = expiry,
                    secure = true,
                    httpOnly = true,
                    hostOnly = true,
                    legacy = false,
                    encrypted = false
                )
            )
        )

        val key = createTestKey()
        val store = RoomCookieStore(dao, AesGcmCookieCipher { key })
        val loaded = store.loadForHost("myquizz.dpdns.org").single()
        assertEquals("legacy-plaintext-cookie", loaded.value)

        val migratedRow = dao.allRows().single()
        assertTrue(migratedRow.encrypted)
        assertTrue(migratedRow.value.startsWith(AesGcmCookieCipher.ENCRYPTED_PREFIX))
        assertNotEquals("legacy-plaintext-cookie", migratedRow.value)
    }

    @Test
    fun tamperedOrUndecryptableCiphertextIsEvictedFailClosed() = runBlocking {
        val dao = InMemoryCookieDao()
        val expiry = System.currentTimeMillis() + 60_000L
        val originalKey = createTestKey()
        val otherKey = createTestKey()
        val originalCipher = AesGcmCookieCipher { originalKey }
        val otherKeyCipher = AesGcmCookieCipher { otherKey }
        val encryptedWithOldKey = originalCipher.encrypt("secret-value", "myquizz.dpdns.org|/|sid")

        dao.upsertAll(
            listOf(
                CookieEntity(
                    name = "sid",
                    domain = "myquizz.dpdns.org",
                    path = "/",
                    value = encryptedWithOldKey,
                    expiresAt = expiry,
                    secure = true,
                    httpOnly = true,
                    hostOnly = true,
                    legacy = false,
                    encrypted = true
                )
            )
        )

        val store = RoomCookieStore(dao, otherKeyCipher)
        assertTrue(store.loadForHost("myquizz.dpdns.org").isEmpty())
        assertTrue(dao.allRows().isEmpty())
    }

    private class CountingCipher(private val delegate: CookieValueCipher) : CookieValueCipher {
        var decryptCalls = 0
        override fun encrypt(plaintext: String, aad: String): String = delegate.encrypt(plaintext, aad)
        override fun decrypt(storedValue: String, aad: String): String? {
            decryptCalls++
            return delegate.decrypt(storedValue, aad)
        }
        override fun isEncrypted(storedValue: String): Boolean = delegate.isEncrypted(storedValue)
    }

    private class InMemoryCookieDao : CookieDao {
        private val rows = LinkedHashMap<Triple<String, String, String>, CookieEntity>()

        fun allRows(): List<CookieEntity> = rows.values.toList()

        override suspend fun findByHost(host: String, now: Long): List<CookieEntity> =
            rows.values.filter {
                it.expiresAt > now && (host == it.domain || host.endsWith(".${it.domain}"))
            }

        override suspend fun upsertAll(cookies: List<CookieEntity>) {
            for (cookie in cookies) {
                rows[Triple(cookie.name, cookie.domain, cookie.path)] = cookie
            }
        }

        override suspend fun deleteByScope(name: String, domain: String, path: String) {
            rows.remove(Triple(name, domain, path))
        }

        override suspend fun deleteLegacy(host: String, name: String, path: String) {
            val iterator = rows.entries.iterator()
            while (iterator.hasNext()) {
                val row = iterator.next().value
                if (row.legacy && row.domain == host && row.name == name && row.path == path) {
                    iterator.remove()
                }
            }
        }

        override suspend fun clear() {
            rows.clear()
        }
    }
}
