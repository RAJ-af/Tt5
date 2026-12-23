package com.example.phonecontrol

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Google Play flavor implementation: phone control via AccessibilityService and
 * notification reading via NotificationListenerService are excluded from the Play build.
 */
object PhoneControlFeature : PhoneControlUiBridge {
    override val isSupported: Boolean = false
    override val buildPostureSummary: String =
        "Build posture: Google Play-compliant (no AccessibilityService automation, no NotificationListenerService, no SMS/Call Log, no broad storage permissions). External OAuth connectors show exact honest status."

    override fun startPhoneControl(context: Context, goal: String): BridgeActionResult =
        BridgeActionResult(
            status = "unsupported",
            verified = false,
            message = "Screen control is only available in the personal sideloaded (direct) build.",
        )

    override fun isNotificationListenerEnabled(context: Context): Boolean = false

    override fun readNotifications(context: Context, limit: Int, appFilter: String): BridgeNotificationsResult =
        BridgeNotificationsResult(
            status = "unsupported",
            verified = false,
            message = "Notification reading is only available in the personal sideloaded (direct) build.",
        )

    override fun openNotificationListenerSettings(context: Context): Boolean = false

    @Composable
    override fun PhoneControlCard(modifier: Modifier) {
        // Intentionally empty in the Play flavor.
    }
}
