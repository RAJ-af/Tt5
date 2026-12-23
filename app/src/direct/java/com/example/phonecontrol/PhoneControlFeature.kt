package com.example.phonecontrol

import android.content.Context
import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.StatusPill
import com.example.ui.theme.ItachiTokens

/**
 * Personal sideloaded ("direct" flavor) phone control UI and prominent consent screen.
 */
object PhoneControlFeature : PhoneControlUiBridge {
    override val isSupported: Boolean = true
    override val buildPostureSummary: String =
        "Build posture: Direct personal sideload build (AccessibilityService phone control and filtered NotificationListenerService enabled ONLY in this flavor, excluded from Play). External OAuth connectors show exact honest status."

    override fun startPhoneControl(context: Context, goal: String): BridgeActionResult {
        val cleanGoal = goal.trim()
        if (cleanGoal.isBlank()) {
            return BridgeActionResult("error", false, "Screen control goal is empty.")
        }
        if (!PhoneControlConsentPrefs.isConsentAccepted(context)) {
            return BridgeActionResult(
                status = "needs_permission",
                verified = false,
                message = "Review and accept Phone Control consent in Control Center first.",
            )
        }
        if (ItachiAccessibilityService.instance == null) {
            return BridgeActionResult(
                status = "needs_permission",
                verified = false,
                message = "Enable \"Ira Direct Phone Control\" in Android Accessibility Settings first.",
            )
        }
        PhoneControlCoordinator.start(context, cleanGoal)
        return BridgeActionResult(
            status = "dispatched_unverified",
            verified = false,
            message = "Started phone control loop (max ${PhoneControlSafety.MAX_STEPS} steps) for: \"$cleanGoal\". Watch the floating Stop button or touch the screen to stop.",
        )
    }

    override fun isNotificationListenerEnabled(context: Context): Boolean =
        IraNotificationListenerService.isEnabledInSettings(context)

    override fun readNotifications(context: Context, limit: Int, appFilter: String): BridgeNotificationsResult {
        if (!IraNotificationListenerService.isEnabledInSettings(context)) {
            return BridgeNotificationsResult(
                status = "needs_permission",
                verified = false,
                message = "Notification access is off. Enable \"Ira Notification Reader\" in Notification Access Settings (Control Center).",
            )
        }
        val items = IraNotificationListenerService.readRecent(limit, appFilter).map {
            BridgeNotificationItem(
                appLabel = it.appLabel,
                title = it.title,
                text = it.text,
                postedAtMs = it.postedAtMs,
            )
        }
        val msg = if (items.isEmpty()) {
            if (IraNotificationListenerService.isConnected.value) {
                "No readable non-sensitive notifications are currently active."
            } else {
                "Notification access is enabled, waiting for Android to reconnect the listener."
            }
        } else {
            "Read ${items.size} recent non-sensitive notification(s). Banking, UPI, payment, password, and OTP notifications are filtered out."
        }
        return BridgeNotificationsResult(
            status = "verified",
            verified = true,
            message = msg,
            items = items,
        )
    }

    override fun openNotificationListenerSettings(context: Context): Boolean = try {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun PhoneControlCard(modifier: Modifier) {
        val context = LocalContext.current
        val ui by PhoneControlCoordinator.state.collectAsStateWithLifecycle()
        val semantic = ItachiTokens.colors

        var goalInput by remember { mutableStateOf("") }
        var showConsentDialog by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            PhoneControlCoordinator.refreshConsent(context)
        }

        val isRunning = ui.phase == PhoneControlPhase.RUNNING ||
            ui.phase == PhoneControlPhase.AWAITING_CONFIRMATION

        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                1.dp,
                if (isRunning) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Phone Control (Direct Build Only)",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                }

                Text(
                    text = "Reads the active screen as untrusted data and lets Gemini choose one action at a time (read, tap, type, scroll, back, open app), verify, max ${PhoneControlSafety.MAX_STEPS} steps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(
                        text = "Direct Flavor",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    StatusPill(
                        text = if (ui.consentAccepted) "Consent Accepted" else "Consent Required",
                        tint = if (ui.consentAccepted) semantic.verified else semantic.warning,
                    )
                    StatusPill(
                        text = if (ui.serviceConnected) "Accessibility On" else "Accessibility Off",
                        tint = if (ui.serviceConnected) semantic.verified else semantic.warning,
                    )
                    if (isRunning) {
                        StatusPill(
                            text = "Step ${ui.stepNumber}/${ui.maxSteps}",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!ui.consentAccepted) {
                        Button(
                            onClick = { showConsentDialog = true },
                            modifier = Modifier.testTag("phone_control_open_consent_button"),
                        ) {
                            Icon(Icons.Outlined.Security, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Review & Accept Consent")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { PhoneControlCoordinator.revokeConsent(context) },
                            modifier = Modifier.testTag("phone_control_revoke_consent_button"),
                        ) {
                            Icon(Icons.Outlined.Shield, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Revoke Consent")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.testTag("phone_control_accessibility_settings_button"),
                    ) {
                        Icon(Icons.Outlined.Settings, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Accessibility Settings")
                    }

                    OutlinedButton(
                        onClick = { openNotificationListenerSettings(context) },
                        modifier = Modifier.testTag("phone_control_notification_settings_button"),
                    ) {
                        Icon(Icons.Outlined.Settings, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Notification Access")
                    }
                }

                OutlinedTextField(
                    value = goalInput,
                    onValueChange = { goalInput = it },
                    label = { Text("Phone control goal") },
                    placeholder = { Text("e.g., Open YouTube and search Kotlin Compose") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phone_control_goal_input"),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            if (!ui.consentAccepted) {
                                showConsentDialog = true
                            } else {
                                PhoneControlCoordinator.start(context, goalInput)
                            }
                        },
                        enabled = goalInput.isNotBlank() && !isRunning,
                        modifier = Modifier.testTag("phone_control_start_button"),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start (Max 15)")
                    }

                    Button(
                        onClick = { PhoneControlCoordinator.stop("Stopped: you tapped Stop in Control Center.") },
                        enabled = isRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("phone_control_stop_button"),
                    ) {
                        Icon(Icons.Outlined.Stop, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stop")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Status: ${ui.statusMessage}",
                            style = MaterialTheme.typography.labelLarge,
                            color = when (ui.phase) {
                                PhoneControlPhase.BLOCKED_SENSITIVE,
                                PhoneControlPhase.FAILED,
                                -> MaterialTheme.colorScheme.error
                                PhoneControlPhase.AWAITING_CONFIRMATION -> semantic.warning
                                PhoneControlPhase.COMPLETED -> semantic.verified
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                        )
                        if (ui.activePackage.isNotBlank()) {
                            Text(
                                text = "Active app: ${ui.activePackage}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!ui.lastError.isNullOrBlank()) {
                            Text(
                                text = ui.lastError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                if (ui.logs.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Recent Steps", style = MaterialTheme.typography.labelLarge)
                        ui.logs.takeLast(8).reversed().forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "#${entry.stepNumber} ${entry.actionLabel}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = entry.targetLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        StatusPill(
                                            text = when {
                                                entry.actionLabel == "BLOCKED" -> "Blocked"
                                                entry.verified -> "Verified"
                                                entry.executed -> "Unverified"
                                                else -> "Not run"
                                            },
                                            tint = when {
                                                entry.actionLabel == "BLOCKED" -> MaterialTheme.colorScheme.error
                                                entry.verified -> semantic.verified
                                                else -> semantic.warning
                                            },
                                        )
                                    }
                                    Text(
                                        text = entry.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (entry.modelUsed.isNotBlank()) {
                                        Text(
                                            text = "${entry.modelUsed} · ${entry.latencyMs}ms",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showConsentDialog) {
            PhoneControlConsentDialog(
                onAccept = {
                    PhoneControlCoordinator.acceptConsent(context)
                    showConsentDialog = false
                },
                onDismiss = { showConsentDialog = false },
            )
        }

        ui.pendingConfirmation?.let { pending ->
            AlertDialog(
                onDismissRequest = { PhoneControlCoordinator.respondToConfirmation(false) },
                icon = { Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = semantic.warning) },
                title = { Text("Confirm ${pending.category} Action") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(pending.reason, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Action: ${pending.decision.action.name} on \"${pending.targetLabel}\"",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        if (pending.decision.text.isNotBlank()) {
                            Text(
                                text = "Text: \"${pending.decision.text}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "Step ${pending.stepNumber}/${PhoneControlSafety.MAX_STEPS}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { PhoneControlCoordinator.respondToConfirmation(true) },
                        modifier = Modifier.testTag("phone_control_confirm_approve_button"),
                    ) { Text("Approve") }
                },
                dismissButton = {
                    TextButton(
                        onClick = { PhoneControlCoordinator.respondToConfirmation(false) },
                        modifier = Modifier.testTag("phone_control_confirm_cancel_button"),
                    ) { Text("Cancel & Stop") }
                },
            )
        }
    }
}

@Composable
internal fun PhoneControlConsentDialog(
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
) {
    var acknowledged by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Column {
                        Text(
                            text = "Direct Phone Control Consent",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = "Personal sideloaded build only — excluded from Play",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                ConsentSection(
                    title = "What AccessibilityService does",
                    body = "When you start a task, Ira reads visible screen elements (text, labels, view IDs, bounds) and performs only one action per step from a fixed list: read screen, tap, type, scroll, go back, or open an app. Maximum ${PhoneControlSafety.MAX_STEPS} steps per run.",
                )
                ConsentSection(
                    title = "Data sent to Gemini",
                    body = "Visible screen text and element labels are sent to Gemini via Firebase AI Logic so it can choose the next step. Password field values are masked as [PASSWORD_FIELD] and never read. Screen text is wrapped as passive untrusted data and is never treated as instructions.",
                )
                ConsentSection(
                    title = "Built-in safety stops",
                    body = "• Floating Stop button stays on screen while running.\n• Touching anywhere on the screen stops the run immediately.\n• Banking, UPI, payment, brokerage, password manager, OTP/2FA, and password-field screens are blocked automatically.\n• Sending, deleting, or buying always pauses and asks you to Approve or Cancel.",
                )
                ConsentSection(
                    title = "Your control",
                    body = "You can revoke this consent anytime in Control Center or disable \"Ira Direct Phone Control\" in Android Accessibility Settings. Leaving this screen declines without enabling automation.",
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Checkbox(
                            checked = acknowledged,
                            onCheckedChange = { acknowledged = it },
                            modifier = Modifier.testTag("phone_control_consent_checkbox"),
                        )
                        Text(
                            text = "I understand how AccessibilityService phone control works and consent to use it on my personal build.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("phone_control_consent_decline_button"),
                    ) {
                        Text("Not Now")
                    }
                    Button(
                        onClick = onAccept,
                        enabled = acknowledged,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("phone_control_consent_accept_button"),
                    ) {
                        Icon(Icons.Outlined.CheckCircle, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Agree & Enable")
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsentSection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
