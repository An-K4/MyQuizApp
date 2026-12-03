package android.kma.myquizzapp.navigation

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppDeepLinkParserTest {

    @Test
    fun parsesAllAllowlistedRoutes() {
        assertEquals(
            AppDeepLink.ResetPassword("DemoTokenValid2026Abcdef"),
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/reset-password/link?token=DemoTokenValid2026Abcdef"
            )
        )
        assertEquals(
            AppDeepLink.JoinRoom("CA4SLT"),
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/join?code=ca4slt"
            )
        )
        assertEquals(
            AppDeepLink.QuizDetail(42L),
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/quizzes/42"
            )
        )
        assertEquals(
            AppDeepLink.QuizPreview(42L),
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/quizzes/42/preview"
            )
        )
        assertEquals(
            AppDeepLink.Discover(topic = "Toán học"),
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/discover?topic=To%C3%A1n+h%E1%BB%8Dc"
            )
        )
        assertEquals(
            AppDeepLink.GameHistoryDetail(9001L),
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/history/9001"
            )
        )
        assertEquals(
            AppDeepLink.Library,
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/library"
            )
        )
    }

    @Test
    fun enforcesExactSixCharAlphanumericJoinCode() {
        assertNull(AppDeepLinkParser.parseRawUrl(Intent.ACTION_VIEW, "https://myquizz.dpdns.org/join?code=ABC12"))
        assertNull(AppDeepLinkParser.parseRawUrl(Intent.ACTION_VIEW, "https://myquizz.dpdns.org/join?code=ABC1234"))
        assertNull(AppDeepLinkParser.parseRawUrl(Intent.ACTION_VIEW, "https://myquizz.dpdns.org/join?code=AB-123"))
        assertNull(AppDeepLinkParser.parseRawUrl(Intent.ACTION_VIEW, "https://myquizz.dpdns.org/join"))
        assertNull(
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/join?code=CA4SLT&extra=1"
            )
        )
    }

    @Test
    fun blocksHttpParameterPollutionPathTraversalAndWebOnlyRoutes() {
        // Duplicate query keys (HPP)
        assertNull(
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/join?code=CA4SLT&code=EVIL99"
            )
        )
        assertNull(
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/reset-password/link?token=ValidToken1234&token=OtherToken5678"
            )
        )
        // Path traversal / encoded dots / slashes
        assertNull(
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/reset-password/link?token=../../evil"
            )
        )
        assertNull(
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/quizzes/..%2fadmin"
            )
        )
        // Non-HTTPS, wrong host, port, userInfo, wrong action
        assertNull(
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "http://myquizz.dpdns.org/join?code=CA4SLT"
            )
        )
        assertNull(
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://evil.myquizz.dpdns.org/join?code=CA4SLT"
            )
        )
        assertNull(
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_VIEW,
                "https://user@myquizz.dpdns.org/join?code=CA4SLT"
            )
        )
        assertNull(
            AppDeepLinkParser.parseRawUrl(
                Intent.ACTION_MAIN,
                "https://myquizz.dpdns.org/join?code=CA4SLT"
            )
        )
        // Web-only routes must fail closed (never hijacked by app)
        assertNull(AppDeepLinkParser.parseRawUrl(Intent.ACTION_VIEW, "https://myquizz.dpdns.org/admin/users"))
        assertNull(AppDeepLinkParser.parseRawUrl(Intent.ACTION_VIEW, "https://myquizz.dpdns.org/auth/callback"))
        assertNull(AppDeepLinkParser.parseRawUrl(Intent.ACTION_VIEW, "https://myquizz.dpdns.org/users/123"))
        assertNull(AppDeepLinkParser.parseRawUrl(Intent.ACTION_VIEW, "https://myquizz.dpdns.org/quizzes/0"))
        assertNull(AppDeepLinkParser.parseRawUrl(Intent.ACTION_VIEW, "https://myquizz.dpdns.org/quizzes/42/edit"))
    }
}
