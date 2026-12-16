package android.kma.myquizzapp.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regression tests for BUG-REG-05:
 * - MainActivity must declare launchMode="singleTask" (or "singleTop") so external App Links
 *   reuse the running Activity via onNewIntent() instead of re-launching Splash in onCreate().
 * - AppNavGraph must wait until NavHost moves past Route.Splash before consuming an incoming deep link.
 */
class DeepLinkManifestRegressionTest {

    @Test
    fun `BUG-REG-05 MainActivity declares singleTask or singleTop launchMode for App Links`() {
        val manifest = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).firstOrNull { it.isFile }?.readText()
            ?: error("Could not locate AndroidManifest.xml")

        val mainActivityBlock = manifest
            .substringAfter("""android:name=".MainActivity"""")
            .substringBefore(">")

        assertTrue(
            "MainActivity must set android:launchMode=\"singleTask\" or \"singleTop\" to avoid restarting Splash on external deep links",
            mainActivityBlock.contains("""android:launchMode="singleTask"""") ||
                mainActivityBlock.contains("""android:launchMode="singleTop"""")
        )
    }

    @Test
    fun `BUG-REG-05 deep link is deferred until NavHost leaves Splash`() {
        assertFalse(isReadyToConsumeDeepLink(hasPendingDeepLink = true, hasCurrentDestination = false, isOnSplash = false))
        assertFalse(isReadyToConsumeDeepLink(hasPendingDeepLink = true, hasCurrentDestination = true, isOnSplash = true))
        assertFalse(isReadyToConsumeDeepLink(hasPendingDeepLink = false, hasCurrentDestination = true, isOnSplash = false))
        assertTrue(isReadyToConsumeDeepLink(hasPendingDeepLink = true, hasCurrentDestination = true, isOnSplash = false))
    }

    @Test
    fun `shouldRefreshSessionOnResume skips refresh inside AuthGraph`() {
        assertFalse(shouldRefreshSessionOnResume(inAuthGraph = true))
        assertTrue(shouldRefreshSessionOnResume(inAuthGraph = false))
    }
}
