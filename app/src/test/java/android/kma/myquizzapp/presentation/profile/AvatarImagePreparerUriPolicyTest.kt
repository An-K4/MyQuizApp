package android.kma.myquizzapp.presentation.profile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarImagePreparerUriPolicyTest {

    @Test
    fun `allows content scheme URIs`() {
        assertTrue(isAllowedContentScheme("content"))
        assertTrue(isAllowedContentScheme("CONTENT"))
        assertTrue(isAllowedContentUriString("content://media/picker/0/com.android.providers.media.photopicker/media/123"))
    }

    @Test
    fun `rejects file resource network and malformed URIs`() {
        assertFalse(isAllowedContentScheme("file"))
        assertFalse(isAllowedContentScheme("android.resource"))
        assertFalse(isAllowedContentScheme("https"))
        assertFalse(isAllowedContentScheme(null))
        assertFalse(isAllowedContentUriString("file:///data/data/android.kma.myquizzapp/databases/app.db"))
        assertFalse(isAllowedContentUriString("android.resource://android.kma.myquizzapp/drawable/ic_launcher"))
        assertFalse(isAllowedContentUriString("https://example.com/avatar.png"))
        assertFalse(isAllowedContentUriString("content:relative-without-authority"))
        assertFalse(isAllowedContentUriString(""))
    }

    @Test
    fun `magic byte check accepts JPEG PNG WebP and rejects spoofed bytes`() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val webp = "RIFF1234WEBP".toByteArray()
        assertTrue(isSupportedAvatarImageMagicBytes(jpeg))
        assertTrue(isSupportedAvatarImageMagicBytes(png))
        assertTrue(isSupportedAvatarImageMagicBytes(webp))
        assertFalse(isSupportedAvatarImageMagicBytes("<html>fake</html>".toByteArray()))
        assertTrue(isValidAvatarJpegPayload(jpeg))
        assertFalse(isValidAvatarJpegPayload(png))
    }
}
