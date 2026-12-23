package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.GuardianBus
import com.example.core.PermissionSnapshot
import com.example.phonecontrol.PhoneControlFeature
import com.example.ui.components.StatusPill
import com.example.ui.theme.ItachiTokens

@Composable
fun PermissionsScreen(
    permissions: PermissionSnapshot,
    onBack: () -> Unit,
    onRequestMic: () -> Unit,
    onRequestCalendar: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestOverlaySettings: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
) {
    val semantic = ItachiTokens.colors
    BackHandler { onBack() }

    val corePermissions = listOf(
        permissions.micGranted,
        permissions.calendarGranted,
        permissions.notificationsGranted,
        permissions.overlayGranted,
    )
    val grantedCount = corePermissions.count { it } +
        if (PhoneControlFeature.isSupported && permissions.notificationListenerGranted) 1 else 0
    val totalCount = corePermissions.size + if (PhoneControlFeature.isSupported) 1 else 0

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Simple top bar
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("permissions_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Permissions",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "$grantedCount of $totalCount active · honest real-time status",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusPill(
                text = if (grantedCount == totalCount) "ALL SET" else "${totalCount - grantedCount} OFF",
                tint = if (grantedCount == totalCount) semantic.verified else semantic.warning,
            )
            Spacer(Modifier.size(8.dp))
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 720.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                PermissionRowCard(
                    icon = Icons.Outlined.Mic,
                    title = "Microphone",
                    description = "Required for real-time Gemini Live voice and hands-free Hinglish commands.",
                    granted = permissions.micGranted,
                    actionLabel = if (permissions.micGranted) "Granted" else "Allow Mic",
                    onAction = onRequestMic,
                    testTag = "perm_mic_button",
                )
            }
            item {
                PermissionRowCard(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "Calendar (Read)",
                    description = "Lets Ira read your upcoming schedule when you ask about meetings or free time.",
                    granted = permissions.calendarGranted,
                    actionLabel = if (permissions.calendarGranted) "Granted" else "Allow Calendar",
                    onAction = onRequestCalendar,
                    testTag = "perm_calendar_button",
                )
            }
            item {
                PermissionRowCard(
                    icon = Icons.Outlined.NotificationsActive,
                    title = "Notifications",
                    description = "Allows routine prep alerts, briefings, and safety reminders.",
                    granted = permissions.notificationsGranted,
                    actionLabel = if (permissions.notificationsGranted) "Granted" else "Allow Alerts",
                    onAction = onRequestNotifications,
                    testTag = "perm_notifications_button",
                )
            }
            item {
                PermissionRowCard(
                    icon = Icons.Outlined.PictureInPictureAlt,
                    title = "Floating Bubble Overlay",
                    description = "Optional draggable quick button over other apps. Always includes an instant Stop action.",
                    granted = permissions.overlayGranted,
                    actionLabel = if (permissions.overlayGranted) "Manage" else "Open Settings",
                    onAction = onRequestOverlaySettings,
                    testTag = "perm_overlay_button",
                )
            }

            if (PhoneControlFeature.isSupported) {
                item {
                    PermissionRowCard(
                        icon = Icons.Outlined.NotificationsNone,
                        title = "Notification Access (Direct Build)",
                        description = "Reads recent non-sensitive notifications only. Banking, UPI, OTP, and password alerts are always blocked.",
                        granted = permissions.notificationListenerGranted,
                        actionLabel = if (permissions.notificationListenerGranted) "Manage" else "Open Settings",
                        onAction = onOpenNotificationAccessSettings,
                        testTag = "perm_notif_listener_button",
                    )
                }
                item {
                    PhoneControlFeature.PhoneControlCard(modifier = Modifier.fillMaxWidth())
                }
            } else {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccessibilityNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Screen Control & Notification Reading",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "Not included in this Play build flavor. Install the personal Direct build to enable Accessibility screen control and filtered Notification Access.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.verified.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Security,
                                contentDescription = null,
                                tint = semantic.verified,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Always Blocked by Ira Safety Rules",
                                style = MaterialTheme.typography.titleSmall,
                                color = semantic.verified,
                            )
                        }
                        GuardianBus.excludedSensitiveCategories.forEach { cat ->
                            Text(
                                text = "• $cat",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun PermissionRowCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String,
) {
    val semantic = ItachiTokens.colors
    val tint = if (granted) semantic.verified else semantic.warning

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, if (granted) tint.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (granted) Icons.Outlined.CheckCircle else icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    text = if (granted) "GRANTED" else "NEEDS ACCESS",
                    tint = tint,
                )
                if (granted) {
                    OutlinedButton(
                        onClick = onAction,
                        modifier = Modifier.testTag(testTag),
                    ) {
                        Text(actionLabel)
                    }
                } else {
                    Button(
                        onClick = onAction,
                        modifier = Modifier.testTag(testTag),
                    ) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}
