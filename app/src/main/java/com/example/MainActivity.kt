package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.example.core.configureAppCheck
import com.example.service.NotificationHelper
import com.example.ui.ItachiRoot

class MainActivity : ComponentActivity() {
    private val requestedTab = mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before rendering UI or creating ViewModels.
        configureAppCheck(this, intent)
        requestedTab.value = extractNavTab(intent)

        enableEdgeToEdge()
        setContent {
            ItachiRoot(
                requestedTab = requestedTab.value,
                onRequestedTabConsumed = { requestedTab.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNavTab(intent)?.let { requestedTab.value = it }
    }

    private fun extractNavTab(intent: Intent?): Int? =
        intent?.getIntExtra(NotificationHelper.EXTRA_NAV_TAB, -1)?.takeIf { it >= 0 }
}
