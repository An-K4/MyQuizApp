package android.kma.myquizzapp.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.KeyGenerator

class GuestIdentityStoreEncryptionTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun testKey() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun `saveGuestSession encrypts guestToken at rest and getGuestTokenOrNull decrypts it`() = runTest {
        val file = File(tempFolder.newFolder(), "guest_identity.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        val key = testKey()
        val cipher = AesGcmGuestTokenCipher { key }
        val store = GuestIdentityStore(dataStore, cipher)

        val secretToken = "raw-guest-token-32bytes-base64url"
        store.saveGuestSession(guestToken = secretToken, guestId = "11111111-2222-3333-4444-555555555555")

        val storedEncrypted = dataStore.data.first()[GuestIdentityStore.KEY_GUEST_TOKEN]
        assertNotNull(storedEncrypted)
        assertTrue(cipher.isEncrypted(storedEncrypted!!))
        assertFalse(storedEncrypted.contains(secretToken))
        assertEquals(secretToken, store.getGuestTokenOrNull())
        assertEquals("11111111-2222-3333-4444-555555555555", store.getGuestIdOrNull())
    }

    @Test
    fun `tampered or legacy unencrypted token fails closed and clears session`() = runTest {
        val file = File(tempFolder.newFolder(), "guest_tamper.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        val key = testKey()
        val store = GuestIdentityStore(dataStore, AesGcmGuestTokenCipher { key })

        store.saveGuestSession("valid-token-value", "guest-uuid-1")
        dataStore.edit { prefs ->
            prefs[GuestIdentityStore.KEY_GUEST_TOKEN] = "enc:v1:dGFtcGVyZWQtY2lwaGVydGV4dC1ieXRlcw=="
        }

        assertNull(store.getGuestTokenOrNull())
        assertNull(store.getGuestIdOrNull())
        assertNull(dataStore.data.first()[GuestIdentityStore.KEY_GUEST_TOKEN])
    }

    @Test
    fun `clearGuestSession removes both token and guestId`() = runTest {
        val file = File(tempFolder.newFolder(), "guest_clear.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        val key = testKey()
        val store = GuestIdentityStore(dataStore, AesGcmGuestTokenCipher { key })

        store.saveGuestSession("session-token-abc", "guest-uuid-2")
        store.clearGuestSession()

        assertNull(store.getGuestTokenOrNull())
        assertNull(store.getGuestIdOrNull())
    }
}
