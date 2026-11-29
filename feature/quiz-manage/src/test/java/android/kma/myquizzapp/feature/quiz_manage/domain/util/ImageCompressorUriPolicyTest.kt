package android.kma.myquizzapp.feature.quiz_manage.domain.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageCompressorUriPolicyTest {

    @Test
    fun `allows content scheme only`() {
        assertTrue(isAllowedQuizImageUriScheme("content"))
        assertTrue(isAllowedQuizImageUriScheme("Content"))
    }

    @Test
    fun `rejects non content schemes`() {
        assertFalse(isAllowedQuizImageUriScheme("file"))
        assertFalse(isAllowedQuizImageUriScheme("android.resource"))
        assertFalse(isAllowedQuizImageUriScheme("http"))
        assertFalse(isAllowedQuizImageUriScheme("https"))
        assertFalse(isAllowedQuizImageUriScheme(""))
        assertFalse(isAllowedQuizImageUriScheme(null))
    }
}
