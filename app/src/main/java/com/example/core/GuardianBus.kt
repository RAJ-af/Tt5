package com.example.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PermissionSnapshot(
    val micGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val overlayGranted: Boolean = false,
    val calendarGranted: Boolean = false,
    val notificationListenerGranted: Boolean = false,
)

/**
 * GUARDIAN centralized safety bus: coordinates immediate emergency stops across
 * voice, floating bubble overlay, active workflow execution, and WorkManager jobs.
 */
object GuardianBus {
    private val _stopEpoch = MutableStateFlow(0L)
    val stopEpoch: StateFlow<Long> = _stopEpoch.asStateFlow()

    private val _emergencyHalted = MutableStateFlow(false)
    val emergencyHalted: StateFlow<Boolean> = _emergencyHalted.asStateFlow()

    private val _lastStopReason = MutableStateFlow("")
    val lastStopReason: StateFlow<String> = _lastStopReason.asStateFlow()

    val excludedSensitiveCategories: List<String> = listOf(
        "Banking & brokerage apps",
        "UPI & payment apps (GPay, PhonePe, Paytm)",
        "Password managers & passkey vaults",
        "OTP / 2FA authenticator screens",
        "Secure FLAG_SECURE & lock screens",
    )

    fun triggerEmergencyStop(reason: String = "Owner triggered Emergency Stop") {
        _emergencyHalted.value = true
        _lastStopReason.value = reason
        _stopEpoch.value = _stopEpoch.value + 1L
    }

    fun clearHalt() {
        _emergencyHalted.value = false
    }

    fun readPermissions(context: Context): PermissionSnapshot {
        val mic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        val calendar = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val overlay = Settings.canDrawOverlays(context)
        val notifListener = runCatching {
            com.example.phonecontrol.PhoneControlFeature.isNotificationListenerEnabled(context)
        }.getOrDefault(false)
        return PermissionSnapshot(
            micGranted = mic,
            notificationsGranted = notif,
            overlayGranted = overlay,
            calendarGranted = calendar,
            notificationListenerGranted = notifListener,
        )
    }
}
