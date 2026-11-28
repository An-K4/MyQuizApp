package android.kma.myquizzapp.navigation

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PasswordResetDeepLinkParserTest {

    private val validToken = "abcDEF0123456789_-.~xyz"

    @Test
    fun `accepts valid reset-password and reset-password link URLs`() {
        assertEquals(
            validToken,
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/reset-password?token=$validToken",
            ),
        )
        assertEquals(
            validToken,
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/reset-password/link?token=$validToken",
            ),
        )
        assertEquals(
            validToken,
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "HTTPS://MYQUIZZ.DPDNS.ORG/reset-password/link/?foo=bar&token=$validToken",
            ),
        )
    }

    @Test
    fun `rejects non-VIEW actions and explicit intents without ACTION_VIEW`() {
        val url = "https://myquizz.dpdns.org/reset-password/link?token=$validToken"
        assertNull(PasswordResetDeepLinkParser.extractTokenFromRawUrl(Intent.ACTION_MAIN, url))
        assertNull(PasswordResetDeepLinkParser.extractTokenFromRawUrl("custom.ACTION", url))
        assertNull(PasswordResetDeepLinkParser.extractTokenFromRawUrl(null, url))
    }

    @Test
    fun `rejects invalid scheme host port userInfo and unexpected paths`() {
        assertNull(
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "http://myquizz.dpdns.org/reset-password/link?token=$validToken",
            ),
        )
        assertNull(
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "https://evil.example.com/reset-password/link?token=$validToken",
            ),
        )
        assertNull(
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "https://attacker@myquizz.dpdns.org/reset-password/link?token=$validToken",
            ),
        )
        assertNull(
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org:8443/reset-password/link?token=$validToken",
            ),
        )
        assertNull(
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/reset-password-evil?token=$validToken",
            ),
        )
        assertNull(
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/reset-password/link/extra?token=$validToken",
            ),
        )
    }

    @Test
    fun `rejects empty short oversized or unsafe token characters`() {
        assertNull(
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/reset-password/link?token=",
            ),
        )
        assertNull(
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/reset-password/link",
            ),
        )
        assertNull(
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/reset-password/link?token=short",
            ),
        )
        val tooLong = "a".repeat(513)
        assertNull(
            PasswordResetDeepLinkParser.extractTokenFromRawUrl(
                Intent.ACTION_VIEW,
                "https://myquizz.dpdns.org/reset-password/link?token=$tooLong",
            ),
        )
        assertNull(
            PasswordResetDeepLinkParser.extractToken(
                action = Intent.ACTION_VIEW,
                scheme = "https",
                host = "myquizz.dpdns.org",
                port = -1,
                userInfo = null,
                pathSegments = listOf("reset-password", "link"),
                token = "validtoken<script>alert(1)</script>",
            ),
        )
        assertNull(
            PasswordResetDeepLinkParser.extractToken(
                action = Intent.ACTION_VIEW,
                scheme = "https",
                host = "myquizz.dpdns.org",
                port = -1,
                userInfo = null,
                pathSegments = listOf("reset-password", "link"),
                token = "token with spaces",
            ),
        )
    }
}
