package android.kma.myquizzapp.core.datastore

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.guestIdentityDataStore by preferencesDataStore(name = "guest_identity")

/**
 * Lưu định danh và phiên token của người chơi khách (guest).
 *
 * Theo hợp đồng T09 / PR #25 backend:
 * - Backend cấp `guestToken` (32-byte base64url) khi khách join thành công và đối chiếu
 *   qua header `x-guest-token` cho các lần join sau cũng như `/games/history`, `/summary`, `/my-answers`.
 * - `guestToken` được mã hóa AES-256-GCM (Android Keystore) trước khi ghi xuống DataStore;
 *   nếu giải mã thất bại (tamper / corrupt / legacy unencrypted), client xóa dữ liệu lỗi (fail-closed)
 *   và trả `null` để cấp phiên khách sạch mới.
 */
@Singleton
class GuestIdentityStore internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val cipher: GuestTokenCipher
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        cipher: GuestTokenCipher
    ) : this(context.guestIdentityDataStore, cipher)

    /** Đọc `guestToken` đã giải mã; xóa và trả `null` nếu thiếu hoặc bị hỏng/can thiệp. */
    suspend fun getGuestTokenOrNull(): String? {
        val raw = dataStore.data.first()[KEY_GUEST_TOKEN]?.takeIf { it.isNotBlank() } ?: return null
        val decrypted = cipher.decrypt(raw, GUEST_TOKEN_AAD)?.takeIf { it.isNotBlank() }
        if (decrypted == null) {
            clearGuestSession()
            return null
        }
        return decrypted
    }

    /** Lưu `guestToken` đã mã hóa AES-256-GCM (và `player_guest_id` nếu backend trả kèm). */
    suspend fun saveGuestSession(guestToken: String, guestId: String? = null) {
        val trimmed = guestToken.trim()
        require(trimmed.isNotEmpty()) { "guestToken must not be blank" }
        val encryptedToken = cipher.encrypt(trimmed, GUEST_TOKEN_AAD)
        dataStore.edit { prefs ->
            prefs[KEY_GUEST_TOKEN] = encryptedToken
            val cleanId = guestId?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanId != null) {
                prefs[KEY_GUEST_ID] = cleanId
            }
        }
    }

    /** Xóa sạch token và guestId khi phiên hết hạn (`401`), bị thu hồi, hoặc hỏng. */
    suspend fun clearGuestSession() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_GUEST_TOKEN)
            prefs.remove(KEY_GUEST_ID)
        }
    }

    /** Đọc UUID hiện có mà không tạo mới. */
    suspend fun getGuestIdOrNull(): String? =
        dataStore.data.first()[KEY_GUEST_ID]?.takeIf { it.isNotBlank() }

    /** Lấy uuid đã lưu, hoặc sinh mới và lưu lại nếu chưa có. */
    suspend fun getOrCreateGuestId(): String {
        val existing = dataStore.data.first()[KEY_GUEST_ID]
        if (!existing.isNullOrBlank()) return existing

        var result = ""
        dataStore.edit { prefs ->
            val current = prefs[KEY_GUEST_ID]
            result = if (current.isNullOrBlank()) {
                UUID.randomUUID().toString().also { prefs[KEY_GUEST_ID] = it }
            } else {
                current
            }
        }
        return result
    }

    internal companion object {
        @VisibleForTesting
        val KEY_GUEST_ID = stringPreferencesKey("guest_id")

        @VisibleForTesting
        val KEY_GUEST_TOKEN = stringPreferencesKey("guest_token_enc")

        private const val GUEST_TOKEN_AAD = "guest_session_token:v1"
    }
}
