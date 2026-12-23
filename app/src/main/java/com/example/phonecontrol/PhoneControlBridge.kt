package com.example.phonecontrol

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

data class BridgeActionResult(
    val status: String, // verified, dispatched_unverified, needs_permission, unsupported, blocked, error
    val verified: Boolean,
    val message: String,
)

data class BridgeNotificationItem(
    val appLabel: String,
    val title: String,
    val text: String,
    val postedAtMs: Long,
)

data class BridgeNotificationsResult(
    val status: String, // verified, needs_permission, unsupported
    val verified: Boolean,
    val message: String,
    val items: List<BridgeNotificationItem> = emptyList(),
)

/**
 * Flavor-neutral UI & tool contract so the Play flavor compiles with zero AccessibilityService
 * or NotificationListenerService classes, manifest declarations, XML configs, or logic.
 */
interface PhoneControlUiBridge {
    val isSupported: Boolean
    val buildPostureSummary: String

    fun startPhoneControl(context: Context, goal: String): BridgeActionResult
    fun isNotificationListenerEnabled(context: Context): Boolean
    fun readNotifications(context: Context, limit: Int, appFilter: String): BridgeNotificationsResult
    fun openNotificationListenerSettings(context: Context): Boolean

    @Composable
    fun PhoneControlCard(modifier: Modifier)
}
