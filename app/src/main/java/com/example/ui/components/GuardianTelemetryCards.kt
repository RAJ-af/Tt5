package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.GuardianBus
import com.example.core.PermissionSnapshot
import com.example.core.StageStats
import com.example.data.ConnectorState
import com.example.ui.theme.ItachiTokens

@Composable
fun GuardianSafetyCard(
    permissions: PermissionSnapshot,
    emergencyHalted: Boolean,
    lastStopReason: String,
    bubbleRunning: Boolean,
    onEmergencyStop: () -> Unit,
    onResumeFromHalt: () -> Unit,
    onRequestNotifications: () -> Unit,
    onToggleBubble: () -> Unit,
    onRequestOverlaySettings: () -> Unit,
    onScheduleBriefings: () -> Unit,
    onTestBriefingNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = ItachiTokens.colors
    var showOverlayDisclosure by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (emergencyHalted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = "Guardian",
                    tint = if (emergencyHalted) MaterialTheme.colorScheme.error else semantic.verified,
                    modifier = Modifier.size(20.dp),
                )
                Text("GUARDIAN Safety, Bubble & Briefings", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusPill(
                    text = if (emergencyHalted) "HALTED" else "ARMED",
                    tint = if (emergencyHalted) MaterialTheme.colorScheme.error else semantic.verified,
                )
            }

            if (emergencyHalted) {
                Text(
                    text = "Paused: ${lastStopReason.ifBlank { "Emergency Stop triggered" }}. Voice, bubble, and workflows are halted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Button(
                    onClick = onResumeFromHalt,
                    modifier = Modifier.testTag("guardian_resume_button"),
                ) {
                    Text("Resume Operations")
                }
            } else {
                Button(
                    onClick = onEmergencyStop,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().testTag("guardian_emergency_stop_button"),
                ) {
                    Icon(Icons.Outlined.StopCircle, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.emergency_stop))
                }
            }

            // Permission summary rows
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PermissionBadge("Mic", permissions.micGranted, Modifier.weight(1f))
                PermissionBadge("Alerts", permissions.notificationsGranted, Modifier.weight(1f))
                PermissionBadge("Bubble", permissions.overlayGranted, Modifier.weight(1f))
            }

            // Floating bubble control
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.PictureInPictureAlt, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Floating Bubble Overlay", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (permissions.overlayGranted) {
                            if (bubbleRunning) "Active over other apps · tap Stop anytime" else "Permission granted · ready"
                        } else "Optional user-consented overlay permission required",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = bubbleRunning,
                    onCheckedChange = {
                        if (bubbleRunning) onToggleBubble()
                        else if (permissions.overlayGranted) onToggleBubble()
                        else showOverlayDisclosure = true
                    },
                    modifier = Modifier.testTag("floating_bubble_switch"),
                )
            }

            // Briefings & notification controls
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        if (!permissions.notificationsGranted) onRequestNotifications()
                        else onScheduleBriefings()
                    },
                    modifier = Modifier.weight(1f).testTag("schedule_briefings_button"),
                ) {
                    Icon(Icons.Outlined.NotificationsActive, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (permissions.notificationsGranted) "Schedule" else "Allow Alerts")
                }
                OutlinedButton(
                    onClick = onTestBriefingNow,
                    enabled = permissions.notificationsGranted,
                    modifier = Modifier.weight(1f).testTag("test_briefing_button"),
                ) {
                    Text("Test Brief")
                }
            }

            // Explicit excluded sensitive categories
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Excluded Sensitive Categories (Never Read)", style = MaterialTheme.typography.labelMedium, color = semantic.verified)
                    GuardianBus.excludedSensitiveCategories.forEach { cat ->
                        Text("• $cat", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showOverlayDisclosure) {
        AlertDialog(
            onDismissRequest = { showOverlayDisclosure = false },
            title = { Text(stringResource(R.string.overlay_disclosure_title)) },
            text = { Text(stringResource(R.string.overlay_disclosure_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showOverlayDisclosure = false
                        onRequestOverlaySettings()
                    },
                ) { Text("Open Settings") }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayDisclosure = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PermissionBadge(label: String, granted: Boolean, modifier: Modifier = Modifier) {
    val semantic = ItachiTokens.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (granted) semantic.verified.copy(alpha = 0.4f) else semantic.warning.copy(alpha = 0.4f)),
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (granted) "GRANTED" else "OFF",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) semantic.verified else semantic.warning,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NexusWorkspaceSyncCard(
    connectorStates: List<ConnectorState>,
    syncBusy: Boolean,
    onAuthorizeAndSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = ItachiTokens.colors
    val byId = remember(connectorStates) { connectorStates.associateBy { it.connectorId } }
    val workspaceIds = listOf(
        "gmail" to "Gmail (read & draft)",
        "calendar" to "Google Calendar (read)",
        "drive_sheets" to "Google Drive (read)",
        "youtube" to "YouTube Channel (read)",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.CloudSync, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text("NEXUS Google Workspace OAuth", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusPill(if (syncBusy) "SYNCING" else "OAUTH READY", MaterialTheme.colorScheme.primary)
            }
            Text(
                "Uses real Play Services OAuth2 tokens for Gmail sponsor threads, Calendar events, Drive assets, and YouTube stats. Sending email or publishing always requires owner approval.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onAuthorizeAndSync,
                enabled = !syncBusy,
                modifier = Modifier.fillMaxWidth().testTag("sync_workspace_oauth_button"),
            ) {
                Text(if (syncBusy) "Syncing Workspace…" else "Authorize & Sync Google Workspace")
            }
            workspaceIds.forEach { (id, title) ->
                val state = byId[id]
                val status = state?.authStatus ?: "UNAUTHENTICATED"
                val tint = when (status) {
                    "CONNECTED" -> semantic.verified
                    "UNAUTHENTICATED", "DENIED" -> semantic.warning
                    else -> MaterialTheme.colorScheme.error
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            StatusPill(status, tint)
                        }
                        if (!state?.lastSummary.isNullOrBlank()) {
                            Text(state!!.lastSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        state?.items?.take(3)?.forEach { item ->
                            Text("• $item", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LatencyTelemetryCard(
    stats: List<StageStats>,
    spendingLimitInr: Long,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Speed, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text("Real Latency Telemetry (p50 / p95)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusPill("CAP INR $spendingLimitInr", ItachiTokens.colors.verified)
            }
            if (stats.isEmpty()) {
                Text(
                    "No recorded samples yet. Run a command, vision check, daily plan, or voice audition to measure real on-device timings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                stats.forEach { s ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(s.stage, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            Text(
                                text = "n=${s.count} · p50=${s.p50Ms}ms · p95=${s.p95Ms}ms" +
                                    if (s.fallbackCount > 0) " · fb=${s.fallbackCount}" else "",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
