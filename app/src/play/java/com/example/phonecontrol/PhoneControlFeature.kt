package com.example.phonecontrol

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Google Play flavor implementation: phone control via AccessibilityService is
 * intentionally excluded from the Play build.
 */
object PhoneControlFeature : PhoneControlUiBridge {
    override val isSupported: Boolean = false
    override val buildPostureSummary: String =
        "Build posture: Google Play-compliant (no AccessibilityService automation, no SMS/Call Log, no broad storage permissions). External OAuth connectors show exact honest status."

    @Composable
    override fun PhoneControlCard(modifier: Modifier) {
        // Intentionally empty in the Play flavor.
    }
}
