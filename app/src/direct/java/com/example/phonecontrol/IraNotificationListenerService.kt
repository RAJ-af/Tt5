package com.example.phonecontrol

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class CapturedNotification(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postedAtMs: Long,
)

/**
 * Direct-flavor-only NotificationListenerService for reading recent non-sensitive notifications.
 * Strictly skips banking, UPI, payment, password manager, authenticator, and OTP/2FA content.
 */
class IraNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        recordIfAllowed(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        synchronized(lock) {
            buffer.removeAll { it.id == sbn.key }
        }
    }

    private fun refreshActiveNotifications() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        synchronized(lock) {
            buffer.clear()
        }
        active.sortedByDescending { it.postTime }.take(MAX_NOTIFICATIONS).forEach { sbn ->
            recordIfAllowed(sbn)
        }
    }

    private fun recordIfAllowed(sbn: StatusBarNotification) {
        val pkg = sbn.packageName.orEmpty()
        if (pkg.isBlank() || pkg == applicationContext.packageName) return
        if (PhoneControlSafety.isBlockedNotificationPackage(pkg)) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val body = bigText.ifBlank {
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        }
        if (title.isBlank() && body.isBlank()) return

        val combined = "$title $body"
        if (PhoneControlSafety.isSensitiveNotificationText(combined)) return

        val label = resolveAppLabel(pkg)
        val entry = CapturedNotification(
            id = sbn.key ?: "$pkg:${sbn.postTime}",
            packageName = pkg,
            appLabel = PhoneControlSafety.sanitizeScreenText(label, 48),
            title = PhoneControlSafety.sanitizeScreenText(title, 100),
            text = PhoneControlSafety.sanitizeScreenText(body, 220),
            postedAtMs = sbn.postTime,
        )
        synchronized(lock) {
            buffer.removeAll { it.id == entry.id }
            buffer.add(0, entry)
            while (buffer.size > MAX_NOTIFICATIONS) {
                buffer.removeAt(buffer.lastIndex)
            }
        }
    }

    private fun resolveAppLabel(pkg: String): String = try {
        val info = packageManager.getApplicationInfo(pkg, 0)
        packageManager.getApplicationLabel(info).toString()
    } catch (_: Exception) {
        pkg.substringAfterLast('.')
    }

    companion object {
        private const val MAX_NOTIFICATIONS = 40
        private val lock = Any()
        private val buffer = mutableListOf<CapturedNotification>()

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isEnabledInSettings(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                .orEmpty()
            val expected = ComponentName(context, IraNotificationListenerService::class.java).flattenToString()
            val expectedShort = ComponentName(context, IraNotificationListenerService::class.java).flattenToShortString()
            return flat.split(":").any { it.equals(expected, ignoreCase = true) || it.equals(expectedShort, ignoreCase = true) }
        }

        fun readRecent(limit: Int = 10, appFilter: String = ""): List<CapturedNotification> {
            val filterLower = appFilter.trim().lowercase(Locale.ROOT)
            val safeLimit = limit.coerceIn(1, 20)
            return synchronized(lock) {
                buffer
                    .filter { entry ->
                        filterLower.isBlank() ||
                            entry.appLabel.lowercase(Locale.ROOT).contains(filterLower) ||
                            entry.packageName.lowercase(Locale.ROOT).contains(filterLower)
                    }
                    .take(safeLimit)
                    .toList()
            }
        }
    }
}
