package android.kma.myquizzapp.core.database.cookie

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Encrypts and decrypts persisted cookie values at rest while binding each value
 * to its `(domain, path, name)` scope via GCM Additional Authenticated Data (AAD).
 */
interface CookieValueCipher {
    fun encrypt(plaintext: String, aad: String): String

    /** Returns decrypted plaintext, or `null` if the payload is tampered, malformed, or undecryptable. */
    fun decrypt(storedValue: String, aad: String): String?

    fun isEncrypted(storedValue: String): Boolean
}

/**
 * Pure AES-256-GCM cipher implementation shared between production Keystore keys
 * and deterministic JVM unit tests.
 *
 * Wire format: `enc:v1:<base64(iv_12_bytes || ciphertext_with_128bit_gcm_tag)>`
 */
internal class AesGcmCookieCipher(
    private val keyProvider: () -> SecretKey
) : CookieValueCipher {

    override fun encrypt(plaintext: String, aad: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        cipher.updateAAD(aad.toByteArray(StandardCharsets.UTF_8))
        val iv = cipher.iv
        require(iv.size == IV_SIZE_BYTES) { "Unexpected GCM IV size: ${iv.size}" }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return ENCRYPTED_PREFIX + Base64.getEncoder().encodeToString(combined)
    }

    override fun decrypt(storedValue: String, aad: String): String? {
        if (!isEncrypted(storedValue)) return null
        return runCatching {
            val encoded = storedValue.removePrefix(ENCRYPTED_PREFIX)
            val combined = Base64.getDecoder().decode(encoded)
            if (combined.size <= IV_SIZE_BYTES + GCM_TAG_BYTES) return null
            val iv = combined.copyOfRange(0, IV_SIZE_BYTES)
            val ciphertext = combined.copyOfRange(IV_SIZE_BYTES, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aad.toByteArray(StandardCharsets.UTF_8))
            String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        }.getOrNull()
    }

    override fun isEncrypted(storedValue: String): Boolean =
        storedValue.startsWith(ENCRYPTED_PREFIX)

    companion object {
        const val ENCRYPTED_PREFIX = "enc:v1:"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
    }
}

/**
 * Android Keystore-backed AES-256-GCM cipher for Room cookie values.
 * Keeps the database lightweight (zero native SQLCipher overhead) while preventing
 * plaintext session cookie extraction from `myquizz.db`.
 */
@Singleton
class AndroidKeystoreCookieCipher @Inject constructor() : CookieValueCipher {
    private val delegate = AesGcmCookieCipher(::getOrCreateSecretKey)

    override fun encrypt(plaintext: String, aad: String): String = delegate.encrypt(plaintext, aad)

    override fun decrypt(storedValue: String, aad: String): String? = delegate.decrypt(storedValue, aad)

    override fun isEncrypted(storedValue: String): Boolean = delegate.isEncrypted(storedValue)

    @Synchronized
    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "myquizz_cookie_aes_gcm_v1"
        private const val KEY_SIZE_BITS = 256
    }
}
