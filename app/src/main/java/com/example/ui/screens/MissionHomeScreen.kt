package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.ControlActionId
import com.example.core.CoreTheme
import com.example.core.DeviceReadingsReader
import com.example.core.DeviceReadingsSnapshot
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
import com.example.ui.components.HudBottomDock
import com.example.ui.components.HudDockItem
import com.example.ui.components.HudGlassPanel
import com.example.ui.components.HudHoloTelemetryPanel
import com.example.ui.components.HudPanelHeader
import com.example.ui.components.HudResearchGraph
import com.example.ui.components.HudSystemStatusPanel
import com.example.ui.components.HudTodayTimelinePanel
import com.example.ui.components.HudTopCrown
import com.example.ui.components.HudVisorFrame
import com.example.ui.components.OpticalCore
import com.example.ui.components.StatusPill
import com.example.ui.components.rememberHudPalette
import com.example.ui.theme.ItachiTokens
import com.example.ui.theme.OxaniumFamily
import com.example.voice.LiveVoiceState
import com.example.voice.LiveVoiceStatus
import com.example.voice.VoiceStatus
import kotlinx.coroutines.delay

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
    liveVoiceStatus: LiveVoiceStatus = LiveVoiceStatus(),
    connectedMcpCount: Int = 0,
    onToggleDarkTheme: () -> Unit = {},
    onOpenPermissions: () -> Unit = {},
) {
    val context = LocalContext.current
    var commandText by remember { mutableStateOf("") }
    var pendingImageQuestion by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }
    var showTodayPanel by remember { mutableStateOf(false) }
    var showSystemPanel by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var readings by remember { mutableStateOf(DeviceReadingsSnapshot()) }
    val composerFocus = remember { FocusRequester() }

    val semantic = ItachiTokens.colors
    val deepFocus = transient.forceDeepMode
    val hudPalette = rememberHudPalette(deepFocus)
    val coreTheme = safeEnum(profile.coreTheme, CoreTheme.ORIGINAL)
    val presence = safeEnum(profile.presenceMode, PresenceMode.NORMAL)
    val listState = rememberLazyListState()

    // Read real hardware telemetry & update clock smoothly (never fake values)
    LaunchedEffect(Unit) {
        readings = DeviceReadingsReader.read(context)
        while (true) {
            delay(5_000L)
            nowMillis = System.currentTimeMillis()
            readings = DeviceReadingsReader.read(context, readings.memoryHistory)
        }
    }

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

    val voiceActive = voiceStatus.listening || voiceStatus.speaking || liveVoiceStatus.isActive
    val displayCoreState = when {
        liveVoiceStatus.state == LiveVoiceState.LISTENING || voiceStatus.listening -> OpticalCoreState.LISTENING
        liveVoiceStatus.state == LiveVoiceState.SPEAKING || voiceStatus.speaking -> OpticalCoreState.SPEAKING
        liveVoiceStatus.state == LiveVoiceState.THINKING -> OpticalCoreState.FAST_THINKING
        liveVoiceStatus.state == LiveVoiceState.CONNECTING -> OpticalCoreState.FAST_THINKING
        liveVoiceStatus.state == LiveVoiceState.INTERRUPTED -> OpticalCoreState.INTERRUPTED
        transient.aiBusy && deepFocus -> OpticalCoreState.DEEP_REASONING
        deepFocus -> OpticalCoreState.DEEP_REASONING
        transient.aiBusy -> OpticalCoreState.FAST_THINKING
        else -> transient.coreState
    }

    val showLiveTranscript = liveVoiceStatus.isActive ||
        liveVoiceStatus.inputTranscript.isNotBlank() ||
        liveVoiceStatus.outputTranscript.isNotBlank() ||
        voiceStatus.partialTranscript.isNotBlank() ||
        liveVoiceStatus.state == LiveVoiceState.FALLBACK_TTS

    HudVisorFrame(deepFocus = deepFocus) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Exact reverse-engineered ITACHI Crown Plate + Clock Pod + Status Tags
            HudTopCrown(
                assistantName = "IRA",
                micOpen = voiceActive,
                voiceLabel = when {
                    liveVoiceStatus.isActive -> "Live · ${liveVoiceStatus.state.label}"
                    voiceStatus.listening -> "Listening"
                    voiceStatus.speaking -> "Speaking"
                    else -> "Mic closed"
                },
                batteryPercent = readings.batteryPercent,
                batteryCharging = readings.batteryCharging,
                coreOnline = transient.aiReady != false && !emergencyHalted,
                deepFocus = deepFocus,
                nowMillis = nowMillis,
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .padding(top = 4.dp),
            )

            // Compact HUD utility bar (Theme, Permissions, Emergency Stop, Clear)
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when {
                        deepFocus -> "DEEP FOCUS · gemini-4-hydrogen"
                        transient.lastModelUsed.isNotBlank() -> "${transient.lastModelUsed} · ${transient.lastLatencyMs}ms"
                        connectedMcpCount > 0 -> "READY · $connectedMcpCount MCP SERVER(S)"
                        else -> if (presence.suppressSpeech) presence.label.uppercase() else "READY · gemini-3.5-flash-lite"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (deepFocus) hudPalette.hot else hudPalette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onToggleDarkTheme,
                    modifier = Modifier.testTag("toggle_theme_button"),
                ) {
                    Icon(
                        imageVector = if (profile.darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = if (profile.darkTheme) "Switch to light theme" else "Switch to dark theme",
                        tint = hudPalette.hot,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = onOpenPermissions,
                    modifier = Modifier.testTag("open_permissions_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = "Permissions",
                        tint = hudPalette.hot,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = onEmergencyStop,
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = if (emergencyHalted || transient.aiBusy || voiceActive) MaterialTheme.colorScheme.error else hudPalette.muted,
                    ),
                    modifier = Modifier.testTag("header_emergency_stop_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StopCircle,
                        contentDescription = stringResource(R.string.cd_emergency_stop),
                        modifier = Modifier.size(19.dp),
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
                            tint = hudPalette.muted,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            // Main scrollable cockpit stage
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Hero Oculus & Dial
                item(key = "optical_core_section") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        OpticalCore(
                            coreTheme = coreTheme,
                            state = displayCoreState,
                            size = if (messages.isEmpty() && !showLiveTranscript && !showTodayPanel && !showSystemPanel) 198.dp else 112.dp,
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
                                    liveVoiceStatus.state == LiveVoiceState.CONNECTING -> "CONNECTING LIVE"
                                    liveVoiceStatus.state == LiveVoiceState.LISTENING || voiceStatus.listening -> "LISTENING"
                                    liveVoiceStatus.state == LiveVoiceState.SPEAKING || voiceStatus.speaking -> "SPEAKING"
                                    liveVoiceStatus.state == LiveVoiceState.INTERRUPTED -> "INTERRUPTED"
                                    liveVoiceStatus.state == LiveVoiceState.FALLBACK_TTS -> "TTS FALLBACK"
                                    transient.aiBusy -> if (deepFocus) "DEEP THINKING" else "THINKING"
                                    deepFocus -> "DEEP FOCUS"
                                    else -> "READY"
                                },
                                tint = when {
                                    liveVoiceStatus.state == LiveVoiceState.INTERRUPTED ||
                                        liveVoiceStatus.state == LiveVoiceState.FALLBACK_TTS -> semantic.warning
                                    deepFocus -> hudPalette.accent
                                    voiceActive || transient.aiBusy -> hudPalette.hot
                                    else -> semantic.verified
                                },
                            )
                            FilterChip(
                                selected = presence.suppressSpeech,
                                onClick = onCyclePresence,
                                label = { Text(presence.label) },
                                modifier = Modifier.testTag("presence_mode_chip"),
                            )
                        }
                    }
                }

                // Live Voice Transcript Panel (exact HUD chamfered style)
                if (showLiveTranscript) {
                    item(key = "live_transcript_section") {
                        HudGlassPanel(
                            deepFocus = deepFocus,
                            chamfer = 11.dp,
                            showGrid = false,
                            contentPadding = 12.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("live_transcript_card"),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.GraphicEq,
                                    contentDescription = null,
                                    tint = if (liveVoiceStatus.state == LiveVoiceState.FALLBACK_TTS) semantic.warning else hudPalette.hot,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (liveVoiceStatus.state == LiveVoiceState.FALLBACK_TTS) {
                                        "ANDROID TTS FALLBACK"
                                    } else {
                                        "GEMINI LIVE · ${liveVoiceStatus.selectedVoice.uppercase()}"
                                    },
                                    fontFamily = OxaniumFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp,
                                    color = hudPalette.ink,
                                    modifier = Modifier.weight(1f),
                                )
                                if (voiceActive) {
                                    TextButton(onClick = onStopAudio) { Text("Stop") }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            val userLine = liveVoiceStatus.inputTranscript.ifBlank { voiceStatus.partialTranscript }
                            if (userLine.isNotBlank()) {
                                Text(
                                    text = "You: $userLine",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = hudPalette.hot,
                                )
                            }
                            if (liveVoiceStatus.outputTranscript.isNotBlank()) {
                                Text(
                                    text = "Ira: ${liveVoiceStatus.outputTranscript}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = hudPalette.ink,
                                )
                            }
                            if (liveVoiceStatus.state == LiveVoiceState.FALLBACK_TTS && !liveVoiceStatus.lastError.isNullOrBlank()) {
                                Text(
                                    text = liveVoiceStatus.lastError,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.warning,
                                )
                            }
                        }
                    }
                }

                // On-demand ITACHI Cockpit Panels: Today Timeline & System/Holo Telemetry
                if (showTodayPanel) {
                    item(key = "hud_today_panel") {
                        HudTodayTimelinePanel(
                            tasks = tasks,
                            deepFocus = deepFocus,
                            nowMillis = nowMillis,
                            onClose = { showTodayPanel = false },
                        )
                    }
                }
                if (showSystemPanel) {
                    item(key = "hud_system_panel") {
                        HudSystemStatusPanel(
                            readings = readings,
                            deepFocus = deepFocus,
                            onClose = { showSystemPanel = false },
                        )
                    }
                    item(key = "hud_holo_panel") {
                        HudHoloTelemetryPanel(
                            readings = readings,
                            deepFocus = deepFocus,
                        )
                    }
                }

                // Compact HUD Overview + Real Metrics
                if (transient.activeMode != InterfaceMode.AMBIENT) {
                    item(key = "overview_section") {
                        HudGlassPanel(
                            deepFocus = deepFocus,
                            chamfer = 12.dp,
                            contentPadding = 12.dp,
                        ) {
                            HudPanelHeader(
                                title = if (transient.activeMode == InterfaceMode.MISSION) "Briefing" else transient.activeMode.label,
                                rightLabel = if (storage != null) "${String.format("%.0f", storage.freeGb)} GB free" else null,
                                deepFocus = deepFocus,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (transient.activeMode == InterfaceMode.MISSION) greeting
                                else transient.activeMode.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = hudPalette.ink,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HudStatCell("TASKS", openTasks.toString(), deepFocus, Modifier.weight(1f))
                                HudStatCell("PIPELINE", activeVideos.toString(), deepFocus, Modifier.weight(1f))
                                HudStatCell("DEALS", pendingDeals.toString(), deepFocus, Modifier.weight(1f))
                                if (readings.batteryPercent >= 0) {
                                    HudStatCell("BATT", "${readings.batteryPercent}%", deepFocus, Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    item(key = "mode_chips_section") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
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
                    }

                    if (transient.activeMode == InterfaceMode.EXECUTION || transient.activeWorkflowSteps.isNotEmpty()) {
                        item(key = "workflow_actions_section") {
                            ControlActionsLauncherCard(
                                activeSteps = transient.activeWorkflowSteps,
                                onLaunchAction = onLaunchAction,
                            )
                        }
                    }
                    if (risks.isNotEmpty() && transient.activeMode in listOf(InterfaceMode.MISSION, InterfaceMode.FOCUS)) {
                        item(key = "risk_radar_section") {
                            RiskRadarCard(
                                risks = risks.take(3),
                                onQuickAddTask = onQuickAddTask,
                            )
                        }
                    }
                }

                if (micNotice != null) {
                    item(key = "mic_notice") {
                        Surface(
                            shape = CutCornerShape(8.dp),
                            color = semantic.warningContainer,
                            border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = micNotice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }

                itemsIndexed(messages, key = { idx, it -> it.id.ifBlank { "msg_$idx" } }) { _, msg ->
                    ConversationHudItem(
                        message = msg,
                        deepFocus = deepFocus,
                        suggestedTask = if (msg == messages.lastOrNull() && msg.role == "ASSISTANT") {
                            transient.lastSuggestedTask
                        } else "",
                        onCreateSuggestedTask = onQuickAddTask,
                    )
                }

                if (transient.aiBusy) {
                    item(key = "ai_busy_indicator") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (deepFocus) "REASONING DEEPLY · gemini-4-hydrogen…" else "PROCESSING · gemini-3.5-flash-lite…",
                                style = MaterialTheme.typography.labelSmall,
                                color = hudPalette.hot,
                            )
                            LinearProgressIndicator(
                                color = hudPalette.accent,
                                trackColor = hudPalette.accent.copy(alpha = 0.16f),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // Glass Typing Strip (exact match to Typing.cs in techgptoffical/ITACHI)
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AssistChip(
                        onClick = { onSubmitCommand("What should I do today") },
                        label = { Text("Brief") },
                        leadingIcon = { Icon(Icons.Outlined.Bolt, null, Modifier.size(15.dp)) },
                    )
                    AssistChip(
                        onClick = onPlanDay,
                        enabled = !transient.aiBusy,
                        label = { Text("Plan day") },
                        leadingIcon = { Icon(Icons.Outlined.CalendarToday, null, Modifier.size(15.dp)) },
                        modifier = Modifier.testTag("plan_day_chip"),
                    )
                    AssistChip(
                        onClick = onOpenOverlayPanel,
                        label = { Text("Overlay") },
                        leadingIcon = { Icon(Icons.Outlined.PictureInPictureAlt, null, Modifier.size(15.dp)) },
                        modifier = Modifier.testTag("open_overlay_panel_button"),
                    )
                }

                // Glowing bottom-line glass composer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawRect(hudPalette.glassBottom.copy(alpha = 0.88f))
                            drawLine(
                                color = hudPalette.accent,
                                start = Offset(0f, size.height - 1.dp.toPx()),
                                end = Offset(size.width, size.height - 1.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = {
                            pendingImageQuestion = commandText.trim()
                            commandText = ""
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !transient.aiBusy,
                        modifier = Modifier.testTag("pick_image_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ImageSearch,
                            contentDescription = "Attach image for visual analysis",
                            tint = hudPalette.hot,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.command_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = hudPalette.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        singleLine = true,
                        shape = CutCornerShape(6.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedTextColor = hudPalette.ink,
                            unfocusedTextColor = hudPalette.ink,
                            cursorColor = hudPalette.hot,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (commandText.isNotBlank()) {
                                onSubmitCommand(commandText)
                                commandText = ""
                            }
                        }),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(composerFocus)
                            .testTag("command_input"),
                    )
                    if (commandText.isNotBlank()) {
                        FilledIconButton(
                            onClick = {
                                onSubmitCommand(commandText)
                                commandText = ""
                            },
                            enabled = !transient.aiBusy,
                            modifier = Modifier.testTag("send_command_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = stringResource(R.string.cd_send_command),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else if (voiceActive) {
                        FilledIconButton(
                            onClick = onStopAudio,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            modifier = Modifier.testTag("stop_audio_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.StopCircle,
                                contentDescription = stringResource(R.string.cd_stop_audio),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        FilledIconButton(
                            onClick = { triggerVoiceWithPermission() },
                            modifier = Modifier.testTag("voice_input_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = stringResource(R.string.cd_voice_input),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Exact reverse-engineered ITACHI bottom floating chamfered dock!
            HudBottomDock(
                deepFocus = deepFocus,
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .padding(bottom = 6.dp),
                items = listOf(
                    HudDockItem("talk", "Talk", Icons.Outlined.Mic, active = voiceActive, onClick = { triggerVoiceWithPermission() }),
                    HudDockItem("type", "Type", Icons.Outlined.Keyboard, active = commandText.isNotBlank(), onClick = { composerFocus.requestFocus() }),
                    HudDockItem("today", "Today", Icons.Outlined.Today, active = showTodayPanel, onClick = { showTodayPanel = !showTodayPanel }),
                    HudDockItem("system", "System", Icons.Outlined.Memory, active = showSystemPanel, onClick = { showSystemPanel = !showSystemPanel }),
                    HudDockItem("deep", "Deep", Icons.Outlined.Visibility, active = deepFocus, onClick = onToggleDeepMode),
                    HudDockItem("stop", "Stop", Icons.Outlined.StopCircle, isDanger = emergencyHalted, onClick = onEmergencyStop),
                ),
            )
        }
    }
}

@Composable
private fun HudStatCell(
    label: String,
    value: String,
    deepFocus: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = rememberHudPalette(deepFocus)
    Column(
        modifier = modifier
            .background(palette.accent.copy(alpha = 0.08f))
            .padding(vertical = 6.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            fontFamily = OxaniumFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            color = palette.hot,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 8.5.sp,
            color = palette.muted,
        )
    }
}

@Composable
private fun ConversationHudItem(
    message: ChatMessage,
    deepFocus: Boolean,
    suggestedTask: String,
    onCreateSuggestedTask: (String) -> Unit,
) {
    val isUser = message.role == "USER"
    val palette = rememberHudPalette(deepFocus)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        if (isUser) {
            Surface(
                shape = CutCornerShape(8.dp),
                color = palette.accent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.52f)),
                modifier = Modifier.widthIn(max = 520.dp),
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        } else {
            HudGlassPanel(
                deepFocus = deepFocus || message.routingPath == "DEEP",
                chamfer = 10.dp,
                showGrid = false,
                contentPadding = 11.dp,
                modifier = Modifier.widthIn(max = 520.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        text = message.routingPath,
                        tint = if (message.routingPath == "DEEP") palette.accent else palette.hot,
                    )
                    if (message.modelName.isNotBlank()) {
                        Text(
                            text = message.modelName,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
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
                if (message.cardType in listOf("COMPARISON", "RESEARCH", "FACT") && message.cardItems.size >= 2) {
                    HudResearchGraph(
                        title = message.cardTitle,
                        items = message.cardItems,
                        deepFocus = deepFocus,
                    )
                    Spacer(Modifier.height(6.dp))
                }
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
    HudGlassPanel(
        deepFocus = risks.any { it.severity == RiskSeverity.CRITICAL },
        chamfer = 11.dp,
        showGrid = false,
        contentPadding = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("risk_radar_card"),
    ) {
        HudPanelHeader(
            title = "Risk Radar",
            rightLabel = "${risks.size} active",
            rightAccentAmber = true,
            deepFocus = risks.any { it.severity == RiskSeverity.CRITICAL },
        )
        Spacer(Modifier.height(8.dp))
        risks.forEach { risk ->
            val tint = when (risk.severity) {
                RiskSeverity.CRITICAL -> MaterialTheme.colorScheme.error
                RiskSeverity.WARNING -> semantic.warning
                RiskSeverity.INFO -> MaterialTheme.colorScheme.primary
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.WarningAmber, null, tint = tint, modifier = Modifier.size(16.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(risk.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(risk.evidence, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (risk.quickTaskTitle.isNotBlank()) {
                    TextButton(
                        onClick = { onQuickAddTask(risk.quickTaskTitle) },
                        modifier = Modifier.testTag("risk_fix_${risk.id}"),
                    ) { Text("Fix") }
                }
            }
        }
    }
}
