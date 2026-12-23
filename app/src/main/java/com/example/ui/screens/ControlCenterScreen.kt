package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.core.AutonomyMode
import com.example.core.CoreTheme
import com.example.core.DisciplineMode
import com.example.core.HONEST_CONNECTORS
import com.example.core.OpticalCoreState
import com.example.core.PermissionSnapshot
import com.example.core.PresenceMode
import com.example.core.ResourceProfile
import com.example.core.StageStats
import com.example.core.VoiceLanguage
import com.example.core.safeEnum
import com.example.data.ConnectorState
import com.example.data.OwnerProfile
import com.example.data.PronunciationEntry
import com.example.mcp.McpServerState
import com.example.ui.TransientUiState
import com.example.ui.components.GeminiLiveVoiceCard
import com.example.ui.components.GuardianSafetyCard
import com.example.ui.components.LatencyTelemetryCard
import com.example.ui.components.McpServersCard
import com.example.ui.components.NexusWorkspaceSyncCard
import com.example.ui.components.OpticalCore
import com.example.ui.components.StatusPill
import com.example.phonecontrol.PhoneControlFeature
import com.example.ui.theme.ItachiTokens
import com.example.voice.LiveVoiceStatus
import com.example.voice.VoiceStatus

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlCenterScreen(
    profile: OwnerProfile,
    pronunciations: List<PronunciationEntry>,
    transient: TransientUiState,
    voiceStatus: VoiceStatus,
    userEmail: String,
    onUpdateProfile: (Map<String, Any>, String?) -> Unit,
    onAddPronunciation: (String, String, String) -> Unit,
    onDeletePronunciation: (String) -> Unit,
    onSimulateDiscipline: (String, Boolean, Boolean, Boolean) -> Unit,
    onExportJson: () -> Unit,
    onDismissExport: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAllData: () -> Unit,
    onAuditionVoice: (VoiceLanguage, String) -> Unit,
    permissions: PermissionSnapshot,
    emergencyHalted: Boolean,
    lastStopReason: String,
    bubbleRunning: Boolean,
    connectorStates: List<ConnectorState>,
    stageStats: List<StageStats>,
    onEmergencyStop: () -> Unit,
    onResumeFromHalt: () -> Unit,
    onRequestNotifications: () -> Unit,
    onToggleBubble: () -> Unit,
    onRequestOverlaySettings: () -> Unit,
    onScheduleBriefings: () -> Unit,
    onTestBriefingNow: () -> Unit,
    onAuthorizeAndSyncWorkspace: () -> Unit,
    liveVoiceStatus: LiveVoiceStatus = LiveVoiceStatus(),
    onToggleLiveVoice: (Boolean) -> Unit = {},
    onSelectLiveVoice: (String) -> Unit = {},
    onPreviewLiveVoice: (String) -> Unit = {},
    mcpServers: List<McpServerState> = emptyList(),
    onAddMcpServer: (String, String) -> Unit = { _, _ -> },
    onRefreshMcpServer: (String) -> Unit = {},
    onToggleMcpServer: (String, Boolean) -> Unit = { _, _ -> },
    onRemoveMcpServer: (String) -> Unit = {},
    onOpenPermissions: () -> Unit = {},
) {
    val semantic = ItachiTokens.colors
    val coreTheme = safeEnum(profile.coreTheme, CoreTheme.ORIGINAL)
    val autonomy = safeEnum(profile.autonomyMode, AutonomyMode.BALANCED)
    val discipline = safeEnum(profile.disciplineMode, DisciplineMode.CONTEXTUAL)
    val resource = safeEnum(profile.resourceProfile, ResourceProfile.BALANCED)
    val lang = safeEnum(profile.language, VoiceLanguage.HINGLISH)

    var showAddPronunciation by remember { mutableStateOf(false) }
    var showConfirmErase by remember { mutableStateOf(false) }
    var simResearch by remember { mutableStateOf(false) }
    var simBreak by remember { mutableStateOf(false) }
    var simUnsaved by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Text("Control Center", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Permissions, connectors, optical core, voice dictionary, cost guard & privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenPermissions,
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .testTag("control_open_permissions_button"),
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Permissions & Access Status")
            }
        }

        item {
            GeminiLiveVoiceCard(
                liveStatus = liveVoiceStatus,
                onToggleLiveEnabled = onToggleLiveVoice,
                onSelectVoice = onSelectLiveVoice,
                onPreviewVoice = onPreviewLiveVoice,
                modifier = Modifier.widthIn(max = 720.dp),
            )
        }

        item {
            McpServersCard(
                servers = mcpServers,
                onAddServer = onAddMcpServer,
                onRefreshServer = onRefreshMcpServer,
                onToggleServer = onToggleMcpServer,
                onRemoveServer = onRemoveMcpServer,
                modifier = Modifier.widthIn(max = 720.dp),
            )
        }

        item {
            GuardianSafetyCard(
                permissions = permissions,
                emergencyHalted = emergencyHalted,
                lastStopReason = lastStopReason,
                bubbleRunning = bubbleRunning,
                onEmergencyStop = onEmergencyStop,
                onResumeFromHalt = onResumeFromHalt,
                onRequestNotifications = onRequestNotifications,
                onToggleBubble = onToggleBubble,
                onRequestOverlaySettings = onRequestOverlaySettings,
                onScheduleBriefings = onScheduleBriefings,
                onTestBriefingNow = onTestBriefingNow,
                modifier = Modifier.widthIn(max = 720.dp),
            )
        }

        if (PhoneControlFeature.isSupported) {
            item {
                PhoneControlFeature.PhoneControlCard(
                    modifier = Modifier.widthIn(max = 720.dp),
                )
            }
        }

        // Optical Core & Experience
        item {
            ControlCard("Optical Core & Motion", modifier = Modifier.widthIn(max = 720.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    OpticalCore(
                        coreTheme = coreTheme,
                        state = if (transient.forceDeepMode) OpticalCoreState.DEEP_REASONING else OpticalCoreState.IDLE,
                        size = 76.dp,
                        reducedMotion = profile.reducedMotion,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(coreTheme.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Public builds default to Original Aperture. Themed Sharingan/Mangekyo is optional for personal use.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoreTheme.entries.forEach { t ->
                        FilterChip(
                            selected = coreTheme == t,
                            onClick = { onUpdateProfile(mapOf("coreTheme" to t.name), "Core set to ${t.label}") },
                            label = { Text(t.label) },
                        )
                    }
                }
                ToggleRow("Dark graphite theme", profile.darkTheme) { onUpdateProfile(mapOf("darkTheme" to it), null) }
                ToggleRow("Reduced motion", profile.reducedMotion) { onUpdateProfile(mapOf("reducedMotion" to it), null) }
                ToggleRow("Voice speech output", profile.voiceEnabled) { onUpdateProfile(mapOf("voiceEnabled" to it), null) }
                ToggleRow("Procedural sound cues", profile.soundEnabled) { onUpdateProfile(mapOf("soundEnabled" to it), null) }
                ToggleRow("Haptic confirmations", profile.hapticsEnabled) { onUpdateProfile(mapOf("hapticsEnabled" to it), null) }
            }
        }

        // Autonomy, Discipline & Presence
        item {
            ControlCard("Autonomy & Discipline Protocol", modifier = Modifier.widthIn(max = 720.dp)) {
                Text("Autonomy mode", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutonomyMode.entries.forEach { m ->
                        FilterChip(
                            selected = autonomy == m,
                            onClick = { onUpdateProfile(mapOf("autonomyMode" to m.name), "Autonomy: ${m.label}") },
                            label = { Text(m.label) },
                        )
                    }
                }
                Text(autonomy.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Text("Discipline mode", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DisciplineMode.entries.forEach { m ->
                        FilterChip(
                            selected = discipline == m,
                            onClick = { onUpdateProfile(mapOf("disciplineMode" to m.name), "Discipline: ${m.label}") },
                            label = { Text(m.label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("15:10 Discipline Scenario Tester (AT-10)", style = MaterialTheme.typography.labelLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(simResearch, { simResearch = it })
                            Text("Research-related YouTube", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(simBreak, { simBreak = it })
                            Text("Personal break (13:00–15:00)", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(simUnsaved, { simUnsaved = it })
                            Text("Unsaved render/project open", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(
                            onClick = { onSimulateDiscipline("YouTube video feed", simResearch, simBreak, simUnsaved) },
                            modifier = Modifier.testTag("simulate_discipline_button"),
                        ) {
                            Text("Evaluate 15:10 Policy")
                        }
                        transient.disciplineSimulation?.let { sim ->
                            Spacer(Modifier.height(8.dp))
                            StatusPill(
                                text = if (sim.shouldIntervene) "INTERVENE: ${sim.severity}" else "NO ACTION: ${sim.severity}",
                                tint = if (sim.shouldIntervene) semantic.warning else semantic.verified,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(sim.rationale, style = MaterialTheme.typography.bodySmall)
                            Text("Action: ${sim.proposedAction}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Voice & Pronunciation Dictionary
        item {
            ControlCard("Voice Language & Pronunciation Dictionary", modifier = Modifier.widthIn(max = 720.dp)) {
                Text(
                    "Fallback layer: ${voiceStatus.providerLabel}. Used automatically whenever Gemini Live is off or unavailable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoiceLanguage.entries.forEach { vl ->
                        FilterChip(
                            selected = lang == vl,
                            onClick = { onUpdateProfile(mapOf("language" to vl.name), "Language: ${vl.label}") },
                            label = { Text(vl.label) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Voice Audition Lab", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onAuditionVoice(
                                VoiceLanguage.ENGLISH,
                                "Ira ready. vidIQ checks and sponsor drafts are awaiting your review.",
                            )
                        },
                        modifier = Modifier.testTag("audition_en_button"),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Test EN")
                    }
                    OutlinedButton(
                        onClick = {
                            onAuditionVoice(
                                VoiceLanguage.HINDI,
                                "Ira taiyaar hai. vidIQ audit aur agle video ki timeline ready hai.",
                            )
                        },
                        modifier = Modifier.testTag("audition_hi_button"),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Test HI")
                    }
                    OutlinedButton(
                        onClick = {
                            onAuditionVoice(
                                VoiceLanguage.HINGLISH,
                                "Ira online. Aaj vidIQ SEO review aur sponsor draft verify karna hai.",
                            )
                        },
                        modifier = Modifier.testTag("audition_hinglish_button"),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Test Hinglish")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Custom pronunciations (${pronunciations.size})", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { showAddPronunciation = true }) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
                pronunciations.forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("${entry.term} → ${entry.spokenAs}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onDeletePronunciation(entry.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, "Delete entry", Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Resource Profile & Cost Guard
        item {
            ControlCard("Resource Profile & Cost Telemetry", modifier = Modifier.widthIn(max = 720.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResourceProfile.entries.forEach { r ->
                        FilterChip(
                            selected = resource == r,
                            onClick = {
                                onUpdateProfile(
                                    mapOf(
                                        "resourceProfile" to r.name,
                                        "reducedMotion" to (r == ResourceProfile.LITE || r == ResourceProfile.BATTERY_SAVER),
                                    ),
                                    "Profile: ${r.label}",
                                )
                            },
                            label = { Text(r.label) },
                        )
                    }
                }
                Text(resource.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryStat("Total AI", profile.totalAiCalls.toString(), Modifier.weight(1f))
                    TelemetryStat("Fast Path", profile.totalFastCalls.toString(), Modifier.weight(1f))
                    TelemetryStat("Deep Path", profile.totalDeepCalls.toString(), Modifier.weight(1f))
                    TelemetryStat("Spend Cap", "INR ${profile.spendingLimitInr}", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                val statusTint = when {
                    transient.aiReady == false -> MaterialTheme.colorScheme.error
                    transient.aiReady == true && !transient.aiError.isNullOrBlank() -> ItachiTokens.colors.warning
                    transient.aiReady == true -> ItachiTokens.colors.verified
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = "AI Status: ${transient.aiStatusText}",
                    style = MaterialTheme.typography.labelMedium,
                    color = statusTint,
                )
                if (!transient.aiError.isNullOrBlank()) {
                    Text(
                        text = transient.aiError,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusTint,
                    )
                }
                if (transient.lastModelUsed.isNotBlank()) {
                    Text(
                        text = "Last answering model: ${transient.lastModelUsed}" +
                            if (transient.lastLatencyMs > 0L) " (${transient.lastLatencyMs}ms)" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Real Latency Telemetry
        item {
            LatencyTelemetryCard(
                stats = stageStats,
                spendingLimitInr = profile.spendingLimitInr,
                modifier = Modifier.widthIn(max = 720.dp),
            )
        }

        // Real Google Workspace OAuth Connectors
        item {
            NexusWorkspaceSyncCard(
                connectorStates = connectorStates,
                syncBusy = transient.workspaceSyncBusy,
                onAuthorizeAndSync = onAuthorizeAndSyncWorkspace,
                modifier = Modifier.widthIn(max = 720.dp),
            )
        }

        // Honest Connectors Status
        item {
            ControlCard("Connectors & Distribution Boundaries", modifier = Modifier.widthIn(max = 720.dp)) {
                Text(
                    PhoneControlFeature.buildPostureSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HONEST_CONNECTORS.forEach { c ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(c.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    StatusPill(
                                        c.authState,
                                        if (c.availableNow) semantic.verified else semantic.warning,
                                    )
                                }
                                Text(c.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Privacy, Export & Account
        item {
            ControlCard("Account, Privacy & Data Deletion", modifier = Modifier.widthIn(max = 720.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Shield, null, tint = semantic.verified, modifier = Modifier.size(18.dp))
                    Text(userEmail.ifBlank { "Signed-in Google Account" }, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = onExportJson, modifier = Modifier.testTag("export_json_button")) {
                        Icon(Icons.Outlined.Download, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_sign_out))
                    }
                    Button(
                        onClick = { showConfirmErase = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("delete_all_data_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteForever, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Erase Data")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddPronunciation) {
        var term by remember { mutableStateOf("") }
        var spoken by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddPronunciation = false },
            title = { Text("Add Pronunciation Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(term, { term = it }, label = { Text("Written term (e.g., Ira, vidIQ)") }, singleLine = true)
                    OutlinedTextField(spoken, { spoken = it }, label = { Text("Spoken form (e.g., Ee-tah-chee)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (term.isNotBlank() && spoken.isNotBlank()) {
                            onAddPronunciation(term, spoken, "Tech")
                            showAddPronunciation = false
                        }
                    },
                    enabled = term.isNotBlank() && spoken.isNotBlank(),
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showAddPronunciation = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    if (showConfirmErase) {
        AlertDialog(
            onDismissRequest = { showConfirmErase = false },
            title = { Text("Erase All Cloud Data?") },
            text = { Text("This permanently deletes your profile, tasks, memory records, videos, sponsors, messages, audit logs, and workflows from Firestore.") },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmErase = false
                        onDeleteAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete Forever") }
            },
            dismissButton = { TextButton(onClick = { showConfirmErase = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    transient.exportedJsonPreview?.let { json ->
        AlertDialog(
            onDismissRequest = onDismissExport,
            title = { Text("Exported Data (JSON)") },
            text = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = json.take(1800),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            },
            confirmButton = { TextButton(onClick = onDismissExport) { Text(stringResource(R.string.action_close)) } },
        )
    }
}

@Composable
private fun ControlCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun TelemetryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
