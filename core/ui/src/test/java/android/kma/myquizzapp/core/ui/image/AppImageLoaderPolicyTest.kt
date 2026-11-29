package android.kma.myquizzapp.core.ui.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppImageLoaderPolicyTest {

    @Test
    fun `default policy bounds memory and disk cache and disables header revalidation`() {
        val policy = AppImageLoader.defaultPolicy

        assertTrue(policy.memoryCachePercent in 0.10..0.25)
        assertEquals(0.20, policy.memoryCachePercent, 0.0001)
        assertEquals("image_cache", policy.diskCacheDirName)
        assertEquals(50L * 1024L * 1024L, policy.diskCacheMaxBytes)
        assertFalse(policy.respectCacheHeaders)
        assertFalse(policy.crossfadeEnabled)
        assertEquals(15L, policy.connectTimeoutSeconds)
        assertEquals(15L, policy.readTimeoutSeconds)
    }
}
