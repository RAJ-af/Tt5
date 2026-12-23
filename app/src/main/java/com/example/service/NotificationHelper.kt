package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {
    const val CHANNEL_BRIEFINGS = "itachi_briefings"
    const val CHANNEL_OVERLAY = "itachi_overlay"
    const val CHANNEL_GUARDIAN = "itachi_guardian"

    const val NOTIF_ID_OVERLAY = 4101
    const val NOTIF_ID_BRIEFING = 4201
    const val NOTIF_ID_GUARDIAN = 4301

    const val EXTRA_NAV_TAB = "extra_nav_tab"
    const val ACTION_STOP_BUBBLE = "com.aistudio.itachi.action.STOP_BUBBLE"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_BRIEFINGS,
                context.getString(R.string.notif_channel_briefing),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Scheduled work prep, daily brief, and focus review reminders"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_OVERLAY,
                context.getString(R.string.notif_channel_overlay),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Persistent control bar while floating bubble overlay is enabled"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_GUARDIAN,
                context.getString(R.string.notif_channel_guardian),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Emergency stop confirmations and critical risk notifications"
            }
        )
    }

    fun canPostNotifications(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    fun buildOpenAppIntent(context: Context, tabIndex: Int = 0): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAV_TAB, tabIndex)
        }
        return PendingIntent.getActivity(
            context,
            tabIndex,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun postBriefingNotification(context: Context, title: String, body: String, notificationId: Int = NOTIF_ID_BRIEFING) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return
        val notif = NotificationCompat.Builder(context, CHANNEL_BRIEFINGS)
            .setSmallIcon(R.drawable.ic_tile_itachi)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(buildOpenAppIntent(context, 0))
            .setAutoCancel(true)
            .addAction(0, "Open Mission", buildOpenAppIntent(context, 0))
            .addAction(0, "Tasks", buildOpenAppIntent(context, 2))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notif)
        } catch (_: SecurityException) {
        }
    }

    fun postGuardianAlert(context: Context, title: String, body: String) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return
        val notif = NotificationCompat.Builder(context, CHANNEL_GUARDIAN)
            .setSmallIcon(R.drawable.ic_tile_itachi)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(buildOpenAppIntent(context, 3))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_GUARDIAN, notif)
        } catch (_: SecurityException) {
        }
    }

    fun buildOverlayForegroundNotification(context: Context): Notification {
        ensureChannels(context)
        val stopIntent = Intent(context, FloatingBubbleService::class.java).apply {
            action = ACTION_STOP_BUBBLE
        }
        val stopPending = PendingIntent.getService(
            context,
            99,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_OVERLAY)
            .setSmallIcon(R.drawable.ic_tile_itachi)
            .setContentTitle(context.getString(R.string.bubble_active_title))
            .setContentText(context.getString(R.string.bubble_active_text))
            .setContentIntent(buildOpenAppIntent(context, 0))
            .setOngoing(true)
            .addAction(0, context.getString(R.string.action_stop), stopPending)
            .build()
    }
}
