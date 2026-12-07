package android.kma.myquizzapp.security

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Verifies T22 release R8/ProGuard hardening configuration:
 * minification + resource shrinking enabled, debug log stripping configured,
 * source filenames hidden, and serialization keep rules present.
 */
class ReleaseHardeningConfigTest {

    private fun readAppFile(relativePath: String): String {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Could not locate $relativePath from ${File(".").absolutePath}")
        return file.readText()
    }

    @Test
    fun releaseBuildEnablesMinificationAndResourceShrinking() {
        val gradle = readAppFile("build.gradle.kts")
        assertTrue(gradle.contains("isMinifyEnabled = true"))
        assertTrue(gradle.contains("isShrinkResources = true"))
    }

    @Test
    fun proguardRulesStripDebugLogsAndProtectSerialization() {
        val rules = readAppFile("proguard-rules.pro")
        assertTrue(rules.contains("-renamesourcefileattribute SourceFile"))
        assertTrue(rules.contains("-assumenosideeffects class timber.log.Timber"))
        assertTrue(rules.contains("-assumenosideeffects class android.util.Log"))
        assertTrue(rules.contains("kotlinx.serialization.Serializable"))
        assertTrue(rules.contains("android.kma.myquizzapp.core.common.result.Result"))
    }
}
