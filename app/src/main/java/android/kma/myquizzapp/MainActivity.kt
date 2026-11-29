package android.kma.myquizzapp

import android.content.Intent
import android.kma.myquizzapp.core.ui.theme.MyQuizAppTheme
import android.kma.myquizzapp.navigation.AppNavGraph
import android.kma.myquizzapp.navigation.PasswordResetDeepLinkParser
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var deepLinkToken by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle deep link from initial intent
        handleDeepLink(intent)

        setContent {
            MyQuizAppTheme {
                AppNavGraph(
                    initialDeepLinkToken = deepLinkToken,
                    onDeepLinkConsumed = { deepLinkToken = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Handle deep link when app is already running
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val token = PasswordResetDeepLinkParser.extractToken(intent) ?: return
        deepLinkToken = token
        // Clear URI data after consumption so activity recreation does not replay the token.
        intent?.data = null
    }
}