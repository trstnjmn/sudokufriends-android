package de.sudokufriends.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import de.sudokufriends.android.ui.AppNavigation

class MainActivity : ComponentActivity() {

    /** (Zeitstempel, Link) – der Zeitstempel erzwingt auch bei erneutem Antippen eine Reaktion. */
    private val deepLink = mutableStateOf<Pair<Long, String?>>(0L to null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            AppNavigation(deepLinkEvent = deepLink.value)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent?.data?.toString()?.let { uri ->
            deepLink.value = System.currentTimeMillis() to uri
        }
    }
}
