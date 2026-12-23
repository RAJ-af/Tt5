package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.ControlActionId
import com.example.core.CoreTheme
import com.example.core.InterfaceMode
import com.example.core.OpticalCoreState
import com.example.core.PredictedRisk
import com.example.core.PresenceMode
import com.example.core.RiskSeverity
import com.example.core.StorageSnapshot
import com.example.core.safeEnum
import com.example.data.ChatMessage
import com.example.data.CreatorVideo
import com.example.data.ItachiTask
import com.example.data.OwnerProfile
import com.example.data.SponsorDeal
import com.example.ui.TransientUiState
import com.example.ui.components.AdaptiveVisualCard
import com.example.ui.components.ControlActionsLauncherCard
import com.example.ui.components.OpticalCore
import com.example.ui.components.StatusPill
import com.example.ui.theme.ItachiTokens
import com.example.voice.VoiceStatus
import java.util.Locale

@Composable
fun MissionHomeScreen(
    profile: OwnerProfile,
    tasks: List<ItachiTask>,
    videos: List<CreatorVideo>,
    sponsors: List<SponsorDeal>,
    messages: List<ChatMessage>,
    transient: TransientUiState,
    voiceStatus: VoiceStatus,
    greeting: String,
    onSubmitCommand: (String) -> Unit,
    onToggleVoice: () -> Unit,
    onStopAudio: () -> Unit,
    onToggleDeepMode: () -> Unit,
    onOpenOverlayPanel: () -> Unit,
    onClearChat: () -> Unit,
    onCyclePresence: () -> Unit,
    onQuickAddTask: (String) -> Unit,
    risks: List<PredictedRisk>,
    storage: StorageSnapshot?,
    onPlanDay: () -> Unit,
    onAnalyzeImage: (Uri, String) -> Unit,
    onSelectMode: (InterfaceMode) -> Unit,
    onLaunchAction: (ControlActionId) -> Unit,
    onEmergencyStop: () -> Unit,
    emergencyHalted: Boolean,
) {
    val context = LocalContext.current
    var commandText by remember { mutableStateOf("") }
    var pendingImageQuestion by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }
    val semantic = ItachiTokens.colors
    val coreTheme = safeEnum(profile.coreTheme, CoreTheme.ORIGINAL)
    val presence = safeEnum(profile.presenceMode, PresenceMode.NORMAL)
    val listState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAnalyzeImage(uri, pendingImageQuestion)
            pendingImageQuestion = ""
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micNotice = null
            onToggleVoice()
        } else {
            micNotice = context.getString(R.string.mic_permission_needed)
        }
    }

    fun triggerVoiceWithPermission() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            micNotice = null
            onToggleVoice()
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val openTasks = tasks.count { it.status !in listOf("SUCCEEDED", "CANCELLED") }
    val activeVideos = videos.count { it.stage !in listOf("PUBLISHED", "ANALYSIS") }
    val pendingDeals = sponsors.count { it.paymentStatus != "CONFIRMED_PAID" }

    val displayCoreState = when {
        voiceStatus.listening -> OpticalCoreState.LISTENING
        voiceStatus.speaking -> OpticalCoreState.SPEAKING
        transient.aiBusy && transient.forceDeepMode -> OpticalCoreState.DEEP_REASONING
        else -> transient.coreState
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ITACHI",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (transient.lastModelUsed.isNotBlank()) {
                        "${transient.lastModelUsed} · ${transient.lastLatencyMs}ms"
                    } else "${profile.autonomyMode} · ${profile.timezone}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilterChip(
                selected = presence.suppressSpeech,
                onClick = onCyclePresence,
                label = { Text(presence.label) },
                modifier = Modifier.testTag("presence_mode_chip"),
            )
            IconButton(
                onClick = onEmergencyStop,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = if (emergencyHalted || transient.aiBusy) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("header_emergency_stop_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.StopCircle,
                    contentDescription = stringResource(R.string.cd_emergency_stop),
                )
            }
            IconButton(
                onClick = onOpenOverlayPanel,
                modifier = Modifier.testTag("open_overlay_panel_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PictureInPictureAlt,
                    contentDescription = stringResource(R.string.cd_overlay_panel),
                )
            }
            if (messages.isNotEmpty()) {
                IconButton(
                    onClick = onClearChat,
                    modifier = Modifier.testTag("clear_chat_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Clear conversation",
                    )
                }
            }
        }

        // Explicit 8-mode switcher (Section 17)
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InterfaceMode.entries.forEach { mode ->
                FilterChip(
                    selected = transient.activeMode == mode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.label) },
                    modifier = Modifier.testTag("mode_chip_${mode.name.lowercase()}"),
                )
            }
        }

        // Scrollable Ambient Core + Mission Summary + Conversation Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 720.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    OpticalCore(
                        coreTheme = coreTheme,
                        state = displayCoreState,
                        size = if (messages.isEmpty()) 172.dp else 118.dp,
                        reducedMotion = profile.reducedMotion,
                        onTap = { triggerVoiceWithPermission() },
                        onLongPress = onToggleDeepMode,
                        modifier = Modifier.testTag("optical_core_button"),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            text = when {
                                voiceStatus.listening -> "LISTENING"
                                voiceStatus.speaking -> "SPEAKING"
                                transient.aiBusy -> if (transient.forceDeepMode) "DEEP REASONING" else "THINKING"
                                transient.forceDeepMode -> "DEEP ARMED"
                                else -> "AMBIENT"
                            },
                            tint = when {
                                coreTheme == CoreTheme.THEMED_SHARINGAN && transient.forceDeepMode -> semantic.opticalCrimson
                                transient.aiBusy || voiceStatus.listening -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        StatusPill(
                            text = if (coreTheme == CoreTheme.THEMED_SHARINGAN) {
                                if (displayCoreState == OpticalCoreState.DEEP_REASONING || displayCoreState == OpticalCoreState.EXECUTING) "MANGEKYO" else "3-TOMOE"
                            } else "APERTURE",
                            tint = if (coreTheme == CoreTheme.THEMED_SHARINGAN) semantic.opticalCrimson else MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (voiceStatus.partialTranscript.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "\"${voiceStatus.partialTranscript}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (transient.activeMode != InterfaceMode.AMBIENT) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = if (transient.activeMode == InterfaceMode.MISSION) greeting else "${transient.activeMode.label} Mode — ${transient.activeMode.summary}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    MetricBadge("Tasks", openTasks.toString(), Modifier.weight(1f))
                                    MetricBadge("Pipeline", activeVideos.toString(), Modifier.weight(1f))
                                    MetricBadge("Sponsors", pendingDeals.toString(), Modifier.weight(1f))
                                    if (storage != null) {
                                        MetricBadge(
                                            label = "Free",
                                            value = String.format(Locale.US, "%.0fG", storage.freeGb),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                        if (transient.activeMode == InterfaceMode.EXECUTION || transient.activeWorkflowSteps.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            ControlActionsLauncherCard(
                                activeSteps = transient.activeWorkflowSteps,
                                onLaunchAction = onLaunchAction,
                            )
                        }
                        if (risks.isNotEmpty() && transient.activeMode in listOf(InterfaceMode.MISSION, InterfaceMode.FOCUS)) {
                            Spacer(Modifier.height(10.dp))
                            RiskRadarCard(
                                risks = risks.take(3),
                                onQuickAddTask = onQuickAddTask,
                            )
                        }
                    }
                }
            }

            if (micNotice != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.warningContainer,
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = micNotice.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            itemsIndexed(messages, key = { idx, it -> it.id.ifBlank { "msg_$idx" } }) { _, msg ->
                ConversationItem(
                    message = msg,
                    suggestedTask = if (msg == messages.lastOrNull() && msg.role == "ASSISTANT") {
                        transient.lastSuggestedTask
                    } else "",
                    onCreateSuggestedTask = onQuickAddTask,
                )
            }

            if (transient.aiBusy) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (transient.forceDeepMode) "Routing to gemini-4-hydrogen (LOW)…" else "Processing via Gemini…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Fast-path suggestion chips
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AssistChip(
                onClick = { onSubmitCommand("What should I do today") },
                label = { Text("Daily brief") },
                leadingIcon = { Icon(Icons.Outlined.Bolt, null, Modifier.size(16.dp)) },
            )
            AssistChip(
                onClick = onPlanDay,
                enabled = !transient.aiBusy,
                label = { Text("Plan day") },
                leadingIcon = { Icon(Icons.Outlined.CalendarToday, null, Modifier.size(16.dp)) },
                modifier = Modifier.testTag("plan_day_chip"),
            )
            AssistChip(
                onClick = onToggleDeepMode,
                label = { Text(if (transient.forceDeepMode) "Deep: ON" else "Deep mode") },
                leadingIcon = { Icon(Icons.Outlined.Psychology, null, Modifier.size(16.dp)) },
            )
            AssistChip(
                onClick = { onSubmitCommand("Recording mode") },
                label = { Text("Recording mode") },
            )
            AssistChip(
                onClick = { onSubmitCommand("Add task: Review latest thumbnail draft") },
                label = { Text("+ Quick task") },
            )
        }

        // Command composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (voiceStatus.speaking || voiceStatus.listening) {
                    IconButton(
                        onClick = onStopAudio,
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("stop_audio_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.StopCircle,
                            contentDescription = stringResource(R.string.cd_stop_audio),
                        )
                    }
                } else {
                    IconButton(
                        onClick = { triggerVoiceWithPermission() },
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("voice_input_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = stringResource(R.string.cd_voice_input),
                        )
                    }
                }
                IconButton(
                    onClick = {
                        pendingImageQuestion = commandText.trim()
                        commandText = ""
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !transient.aiBusy,
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("pick_image_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ImageSearch,
                        contentDescription = "Attach image for visual analysis",
                    )
                }
                OutlinedTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.command_hint),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (commandText.isNotBlank()) {
                            onSubmitCommand(commandText)
                            commandText = ""
                        }
                    }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_input"),
                )
                IconButton(
                    onClick = {
                        if (commandText.isNotBlank()) {
                            onSubmitCommand(commandText)
                            commandText = ""
                        }
                    },
                    enabled = commandText.isNotBlank() && !transient.aiBusy,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("send_command_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = stringResource(R.string.cd_send_command),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricBadge(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ConversationItem(
    message: ChatMessage,
    suggestedTask: String,
    onCreateSuggestedTask: (String) -> Unit,
) {
    val isUser = message.role == "USER"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp,
            ),
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                1.dp,
                if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier.widthIn(max = 520.dp),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (!isUser) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            text = message.routingPath,
                            tint = if (message.routingPath == "DEEP") ItachiTokens.colors.opticalCrimson
                            else MaterialTheme.colorScheme.primary,
                        )
                        if (message.modelName.isNotBlank()) {
                            Text(
                                text = message.modelName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        val hasVisibleCard = !isUser &&
            message.cardType.isNotBlank() &&
            message.cardType != "NONE" &&
            !(message.cardType == "CHECKLIST" && message.cardItems.none { it.isNotBlank() })
        AnimatedVisibility(visible = hasVisibleCard) {
            Column {
                Spacer(Modifier.height(6.dp))
                AdaptiveVisualCard(
                    cardType = message.cardType,
                    title = message.cardTitle,
                    subtitle = message.cardSubtitle,
                    items = message.cardItems,
                    modelName = message.modelName,
                    latencyMs = message.latencyMs,
                    suggestedTaskTitle = suggestedTask,
                    onCreateSuggestedTask = onCreateSuggestedTask,
                )
            }
        }
    }
}

@Composable
private fun RiskRadarCard(
    risks: List<PredictedRisk>,
    onQuickAddTask: (String) -> Unit,
) {
    val semantic = ItachiTokens.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("risk_radar_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = "Risk Radar",
                    tint = semantic.warning,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Risk Radar",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(
                    text = "${risks.size} active",
                    tint = if (risks.any { it.severity == RiskSeverity.CRITICAL }) MaterialTheme.colorScheme.error else semantic.warning,
                )
            }
            risks.forEach { risk ->
                val tint = when (risk.severity) {
                    RiskSeverity.CRITICAL -> MaterialTheme.colorScheme.error
                    RiskSeverity.WARNING -> semantic.warning
                    RiskSeverity.INFO -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusPill(text = risk.severity.label.uppercase(), tint = tint)
                                Text(
                                    text = risk.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = risk.evidence,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = risk.proposedSolution,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (risk.quickTaskTitle.isNotBlank()) {
                            TextButton(
                                onClick = { onQuickAddTask(risk.quickTaskTitle) },
                                modifier = Modifier.testTag("risk_fix_${risk.id}"),
                            ) {
                                Text("Fix")
                            }
                        }
                    }
                }
            }
        }
    }
}
