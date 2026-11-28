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
}
