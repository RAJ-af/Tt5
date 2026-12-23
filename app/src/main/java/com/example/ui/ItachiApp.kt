package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.CoreTheme
import com.example.core.GuardianBus
import com.example.core.OpticalCoreState
import com.example.core.PredictEngine
import com.example.core.PresenceMode
import com.example.core.TelemetryCalculator
import com.example.core.safeEnum
import com.example.data.ItachiRepository
import com.example.data.NexusWorkspaceClient
import com.example.data.OwnerProfile
import com.example.phonecontrol.PhoneControlFeature
import com.example.service.FloatingBubbleService
import com.example.ui.components.BriefingStartupOverlay
import com.example.ui.components.OpticalCore
import com.example.ui.components.signOutUser
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ControlCenterScreen
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.MemoryTasksScreen
import com.example.ui.screens.MissionHomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.theme.ItachiTheme
import com.google.android.gms.auth.api.identity.Identity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.TimeZone

private data class NavDest(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val NAV_DESTINATIONS = listOf(
    NavDest(R.string.nav_mission, Icons.Filled.Home, Icons.Outlined.Home),
    NavDest(R.string.nav_studio, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary),
    NavDest(R.string.nav_memory, Icons.Filled.Memory, Icons.Outlined.Memory),
    NavDest(R.string.nav_control, Icons.Filled.Tune, Icons.Outlined.Tune),
)

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun ItachiRoot(
    requestedTab: Int? = null,
    onRequestedTabConsumed: () -> Unit = {},
) {
    val auth = remember { Firebase.auth }
    val user by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val currentUser = user

    if (currentUser == null) {
        ItachiTheme(darkTheme = true) {
            AuthScreen(onAuthSuccess = {})
        }
    } else {
        key(currentUser.uid) {
            AuthenticatedItachiShell(
                currentUserId = currentUser.uid,
                userDisplayName = currentUser.displayName.orEmpty(),
                userEmail = currentUser.email.orEmpty(),
                requestedTab = requestedTab,
                onRequestedTabConsumed = onRequestedTabConsumed,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedItachiShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    requestedTab: Int? = null,
    onRequestedTabConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vm: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                MainViewModel(
                    repository = ItachiRepository(db),
                    currentUserId = currentUserId,
                    appContext = app,
                )
            }
        },
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val tasksState by vm.tasksState.collectAsStateWithLifecycle()
    val memoriesState by vm.memoriesState.collectAsStateWithLifecycle()
    val videosState by vm.videosState.collectAsStateWithLifecycle()
    val sponsorsState by vm.sponsorsState.collectAsStateWithLifecycle()
    val messagesState by vm.messagesState.collectAsStateWithLifecycle()
    val auditsState by vm.auditsState.collectAsStateWithLifecycle()
    val pronunciationsState by vm.pronunciationsState.collectAsStateWithLifecycle()
    val workflowsState by vm.workflowsState.collectAsStateWithLifecycle()
    val offlineQueueState by vm.offlineQueueState.collectAsStateWithLifecycle()
    val telemetryState by vm.telemetryState.collectAsStateWithLifecycle()
    val connectorStatesFlow by vm.connectorStates.collectAsStateWithLifecycle()
    val transient by vm.transient.collectAsStateWithLifecycle()
    val voiceStatus by vm.voiceStatus.collectAsStateWithLifecycle()
    val liveVoiceStatus by vm.liveVoiceStatus.collectAsStateWithLifecycle()
    val mcpServers by vm.mcpServers.collectAsStateWithLifecycle()
    val emergencyHalted by GuardianBus.emergencyHalted.collectAsStateWithLifecycle()
    val lastStopReason by GuardianBus.lastStopReason.collectAsStateWithLifecycle()
    val bubbleRunning by FloatingBubbleService.isRunning.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    var permissions by remember { mutableStateOf(GuardianBus.readPermissions(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = GuardianBus.readPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissions = GuardianBus.readPermissions(context)
        if (granted) vm.scheduleBriefingsNow(context)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissions = GuardianBus.readPermissions(context)
    }

    val calendarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissions = GuardianBus.readPermissions(context)
        vm.onCalendarPermissionResult(granted)
    }

    val overlaySettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        permissions = GuardianBus.readPermissions(context)
        if (Settings.canDrawOverlays(context)) {
            FloatingBubbleService.start(context)
        }
    }

    val oauthAuthLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            try {
                val authResult = Identity.getAuthorizationClient(context)
                    .getAuthorizationResultFromIntent(res.data!!)
                val token = NexusWorkspaceClient.extractToken(authResult)
                if (!token.isNullOrBlank()) {
                    vm.syncWorkspaceWithToken(token)
                } else {
                    vm.recordWorkspaceConnectorError("Google OAuth returned no access token.")
                }
            } catch (e: Exception) {
                vm.recordWorkspaceConnectorError(e.localizedMessage ?: "OAuth consent failed.")
            }
        } else {
            vm.recordWorkspaceConnectorError("Google Workspace authorization was cancelled or declined.")
        }
    }

    fun startWorkspaceAuthorization() {
        val req = NexusWorkspaceClient.buildAuthorizationRequest()
        Identity.getAuthorizationClient(context)
            .authorize(req)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    val intentSender = result.pendingIntent?.intentSender
                    if (intentSender != null) {
                        oauthAuthLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                    } else {
                        vm.recordWorkspaceConnectorError("Missing OAuth consent intent.")
                    }
                } else {
                    val token = NexusWorkspaceClient.extractToken(result)
                    if (!token.isNullOrBlank()) {
                        vm.syncWorkspaceWithToken(token)
                    } else {
                        vm.recordWorkspaceConnectorError("No OAuth token returned. Check granted scopes.")
                    }
                }
            }
            .addOnFailureListener { e ->
                vm.recordWorkspaceConnectorError(e.localizedMessage ?: "AuthorizationClient failed.")
            }
    }

    val loadedProfile = (profileState as? DataState.Ready)?.data
    val darkTheme = loadedProfile?.darkTheme ?: true

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showPermissionsScreen by rememberSaveable { mutableStateOf(false) }
    val snackbarHost = remember { SnackbarHostState() }

    LaunchedEffect(transient.statusBanner, transient.errorBanner) {
        val msg = transient.errorBanner ?: transient.statusBanner
        if (msg != null) {
            snackbarHost.showSnackbar(msg)
            vm.clearBanners()
        }
    }

    LaunchedEffect(transient.requestedNavIndex) {
        transient.requestedNavIndex?.let {
            selectedTab = it.coerceIn(0, NAV_DESTINATIONS.lastIndex)
            vm.clearRequestedNav()
        }
    }

    LaunchedEffect(requestedTab) {
        requestedTab?.let {
            selectedTab = it.coerceIn(0, NAV_DESTINATIONS.lastIndex)
            onRequestedTabConsumed()
        }
    }

    LaunchedEffect(transient.requestCalendarPermission) {
        if (transient.requestCalendarPermission) {
            vm.consumeCalendarPermissionRequest()
            calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
        }
    }

    LaunchedEffect(transient.requestNotificationAccess) {
        if (transient.requestNotificationAccess) {
            vm.consumeNotificationAccessRequest()
            PhoneControlFeature.openNotificationListenerSettings(context)
        }
    }

    BackHandler(enabled = showPermissionsScreen || selectedTab != 0) {
        if (showPermissionsScreen) showPermissionsScreen = false
        else selectedTab = 0
    }

    ItachiTheme(darkTheme = darkTheme) {
        // Onboarding gate until OwnerProfile is saved
        if (profileState is DataState.Loading) {
            BriefingStartupOverlay(
                coreTheme = CoreTheme.ORIGINAL,
                reducedMotion = false,
                firestoreConnected = false,
                voiceReady = voiceStatus.ttsReady,
                aiReady = transient.aiReady,
                aiStatusText = transient.aiStatusText,
                aiError = transient.aiError,
                onFinished = {},
            )
            return@ItachiTheme
        }

        if (loadedProfile == null || !loadedProfile.onboardingComplete) {
            OnboardingScreen(
                initialName = userDisplayName.ifBlank { "Creator" },
                userId = currentUserId,
                onComplete = { profile -> vm.completeOnboarding(profile) },
            )
            return@ItachiTheme
        }

        if (!transient.startupFinished) {
            BriefingStartupOverlay(
                coreTheme = safeEnum(loadedProfile.coreTheme, CoreTheme.ORIGINAL),
                reducedMotion = loadedProfile.reducedMotion,
                firestoreConnected = profileState is DataState.Ready,
                voiceReady = voiceStatus.ttsReady,
                aiReady = transient.aiReady,
                aiStatusText = transient.aiStatusText,
                aiError = transient.aiError,
                onFinished = { vm.markStartupFinished() },
            )
            return@ItachiTheme
        }

        val tasks = (tasksState as? DataState.Ready)?.data.orEmpty()
        val memories = (memoriesState as? DataState.Ready)?.data.orEmpty()
        val videos = (videosState as? DataState.Ready)?.data.orEmpty()
        val sponsors = (sponsorsState as? DataState.Ready)?.data.orEmpty()
        val messages = (messagesState as? DataState.Ready)?.data.orEmpty()
        val audits = (auditsState as? DataState.Ready)?.data.orEmpty()
        val pronunciations = (pronunciationsState as? DataState.Ready)?.data.orEmpty()
        val workflows = (workflowsState as? DataState.Ready)?.data.orEmpty()
        val offlineQueue = (offlineQueueState as? DataState.Ready)?.data.orEmpty()
        val telemetrySamples = (telemetryState as? DataState.Ready)?.data.orEmpty()
        val connectorStates = (connectorStatesFlow as? DataState.Ready)?.data.orEmpty()
        val stageStats = remember(telemetrySamples) { TelemetryCalculator.summarizeByStage(telemetrySamples) }
        val risks = remember(tasks, videos, sponsors, transient.storageSnapshot) {
            PredictEngine.analyze(tasks, videos, sponsors, transient.storageSnapshot)
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHost) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            NAV_DESTINATIONS.forEachIndexed { idx, dest ->
                                val selected = selectedTab == idx
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { selectedTab = idx },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            Spacer(Modifier.height(12.dp))
                            NAV_DESTINATIONS.forEachIndexed { idx, dest ->
                                val selected = selectedTab == idx
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTab = idx },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (showPermissionsScreen) {
                            PermissionsScreen(
                                permissions = permissions,
                                onBack = { showPermissionsScreen = false },
                                onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                onRequestCalendar = { calendarLauncher.launch(Manifest.permission.READ_CALENDAR) },
                                onRequestNotifications = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        vm.scheduleBriefingsNow(context)
                                    }
                                },
                                onRequestOverlaySettings = {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}"),
                                    )
                                    overlaySettingsLauncher.launch(intent)
                                },
                                onOpenNotificationAccessSettings = {
                                    PhoneControlFeature.openNotificationListenerSettings(context)
                                },
                            )
                        } else when (selectedTab) {
                            0 -> MissionHomeScreen(
                                profile = loadedProfile,
                                tasks = tasks,
                                videos = videos,
                                sponsors = sponsors,
                                messages = messages,
                                transient = transient,
                                voiceStatus = voiceStatus,
                                greeting = vm.buildDailyGreeting(),
                                onSubmitCommand = vm::submitCommand,
                                onToggleVoice = vm::toggleVoiceListening,
                                onStopAudio = vm::stopAudioOutput,
                                onToggleDeepMode = vm::toggleForceDeepMode,
                                onOpenOverlayPanel = { vm.setOverlaySheetOpen(true) },
                                onClearChat = vm::clearConversation,
                                onCyclePresence = {
                                    val curr = safeEnum(loadedProfile.presenceMode, PresenceMode.NORMAL)
                                    val next = PresenceMode.entries[(curr.ordinal + 1) % PresenceMode.entries.size]
                                    vm.updateProfile(mapOf("presenceMode" to next.name), "Presence: ${next.label}")
                                },
                                onQuickAddTask = { title ->
                                    vm.addTask(title, "Suggested by Ira", "MEDIUM", "", false)
                                },
                                risks = risks,
                                storage = transient.storageSnapshot,
                                onPlanDay = vm::generateDailySchedule,
                                onAnalyzeImage = { uri, q -> vm.analyzeSelectedImage(uri, q, context) },
                                onSelectMode = vm::setMode,
                                onLaunchAction = { action -> vm.launchControlAction(action, context) },
                                onEmergencyStop = { vm.triggerEmergencyStop("Owner tapped Stop", context) },
                                emergencyHalted = emergencyHalted,
                                liveVoiceStatus = liveVoiceStatus,
                                connectedMcpCount = mcpServers.count { it.config.enabled && it.status == com.example.mcp.McpServerStatus.CONNECTED },
                                onToggleDarkTheme = {
                                    val nextDark = !loadedProfile.darkTheme
                                    vm.updateProfile(mapOf("darkTheme" to nextDark), if (nextDark) "Dark theme enabled" else "Light theme enabled")
                                },
                                onOpenPermissions = { showPermissionsScreen = true },
                            )
                            1 -> CreatorStudioScreen(
                                videos = videos,
                                sponsors = sponsors,
                                transient = transient,
                                onAddVideo = vm::addVideo,
                                onAdvanceVideoStage = vm::advanceVideoStage,
                                onDeleteVideo = vm::deleteVideo,
                                onAddSponsor = vm::addSponsor,
                                onUpdateSponsorStatus = vm::updateSponsorStatus,
                                onAnalyzeSponsorThread = vm::analyzeSponsorThread,
                                onDeleteSponsor = vm::deleteSponsor,
                                onResearchConcepts = vm::researchVideoConcepts,
                            )
                            2 -> MemoryTasksScreen(
                                tasks = tasks,
                                memories = memories,
                                workflows = workflows,
                                audits = audits,
                                transient = transient,
                                onAddTask = vm::addTask,
                                onTransitionTask = vm::transitionTask,
                                onDeleteTask = vm::deleteTask,
                                onAddMemory = vm::addMemory,
                                onCorrectMemory = vm::correctMemory,
                                onDeleteMemory = vm::deleteMemory,
                                onImportDecisions = vm::importDecisionsFromText,
                                onAddWorkflow = vm::addWorkflow,
                                onDeleteWorkflow = vm::deleteWorkflow,
                                onRunWorkflow = vm::runWorkflow,
                                offlineQueue = offlineQueue,
                                onEnqueueOffline = { payload -> vm.enqueueOfflineTask(payload, context) },
                                onReplayOffline = vm::replayOfflineItem,
                                onDeleteOffline = vm::deleteOfflineItem,
                            )
                            3 -> ControlCenterScreen(
                                profile = loadedProfile,
                                pronunciations = pronunciations,
                                transient = transient,
                                voiceStatus = voiceStatus,
                                userEmail = userEmail,
                                onUpdateProfile = vm::updateProfile,
                                onAddPronunciation = vm::addPronunciation,
                                onDeletePronunciation = vm::deletePronunciation,
                                onSimulateDiscipline = vm::simulateDiscipline,
                                onExportJson = vm::generateExportPreview,
                                onDismissExport = vm::dismissExportPreview,
                                onSignOut = { signOutUser(context, scope) },
                                onDeleteAllData = vm::deleteAllData,
                                onAuditionVoice = vm::auditionVoice,
                                permissions = permissions,
                                emergencyHalted = emergencyHalted,
                                lastStopReason = lastStopReason,
                                bubbleRunning = bubbleRunning,
                                connectorStates = connectorStates,
                                stageStats = stageStats,
                                onEmergencyStop = { vm.triggerEmergencyStop("Owner tapped Stop in Control Center", context) },
                                onResumeFromHalt = { vm.resumeFromEmergencyStop(context) },
                                onRequestNotifications = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        vm.scheduleBriefingsNow(context)
                                    }
                                },
                                onToggleBubble = {
                                    if (bubbleRunning) FloatingBubbleService.stop(context)
                                    else FloatingBubbleService.start(context)
                                },
                                onRequestOverlaySettings = {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}"),
                                    )
                                    overlaySettingsLauncher.launch(intent)
                                },
                                onScheduleBriefings = { vm.scheduleBriefingsNow(context) },
                                onTestBriefingNow = { vm.testBriefingNow(context) },
                                onAuthorizeAndSyncWorkspace = ::startWorkspaceAuthorization,
                                liveVoiceStatus = liveVoiceStatus,
                                onToggleLiveVoice = vm::toggleLiveVoiceEnabled,
                                onSelectLiveVoice = vm::selectLiveVoice,
                                onPreviewLiveVoice = vm::previewLiveVoice,
                                mcpServers = mcpServers,
                                onAddMcpServer = vm::addMcpServer,
                                onRefreshMcpServer = vm::refreshMcpServer,
                                onToggleMcpServer = vm::toggleMcpServer,
                                onRemoveMcpServer = vm::removeMcpServer,
                                onOpenPermissions = { showPermissionsScreen = true },
                            )
                        }
                    }
                }
            }

            if (transient.overlaySheetOpen) {
                val visorOn by FloatingBubbleService.visorActive.collectAsStateWithLifecycle()
                ModalBottomSheet(onDismissRequest = { vm.setOverlaySheetOpen(false) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OpticalCore(
                            coreTheme = safeEnum(loadedProfile.coreTheme, CoreTheme.ORIGINAL),
                            state = if (transient.forceDeepMode) OpticalCoreState.DEEP_REASONING else OpticalCoreState.IDLE,
                            size = 110.dp,
                            reducedMotion = loadedProfile.reducedMotion,
                        )
                        Text("IRA Holographic Overlay", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (permissions.overlayGranted) {
                                "Floating mini Oculus Eye + chamfered HUD strip + optional non-touchable full-screen visor rim."
                            } else {
                                "Allow 'Display over other apps' to float IRA's holographic eye and ambient visor rim over other apps."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (permissions.overlayGranted) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        if (bubbleRunning) FloatingBubbleService.stop(context)
                                        else FloatingBubbleService.start(context)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("overlay_sheet_toggle_eye_button"),
                                ) {
                                    Text(if (bubbleRunning) "Hide Eye" else "Launch Eye")
                                }
                                Button(
                                    onClick = { FloatingBubbleService.toggleVisor(context) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("overlay_sheet_toggle_rim_button"),
                                ) {
                                    Text(if (visorOn) "Hide Rim" else "Show Rim")
                                }
                            }
                        } else {
                            Button(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}"),
                                    )
                                    overlaySettingsLauncher.launch(intent)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("overlay_sheet_grant_permission_button"),
                            ) {
                                Text("Grant Overlay Permission")
                            }
                        }
                        TextButton(onClick = { vm.setOverlaySheetOpen(false) }) {
                            Text(stringResource(R.string.action_close))
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }

            transient.pendingToolConfirmation?.let { pending ->
                AlertDialog(
                    onDismissRequest = vm::declinePendingToolConfirmation,
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                    },
                    title = { Text(pending.title) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(pending.summary, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Action category: ${pending.category} (${pending.toolName})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = vm::approvePendingToolConfirmation,
                            modifier = Modifier.testTag("ira_tool_confirm_approve_button"),
                        ) {
                            Text("Approve")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = vm::declinePendingToolConfirmation,
                            modifier = Modifier.testTag("ira_tool_confirm_cancel_button"),
                        ) {
                            Text("Cancel")
                        }
                    },
                )
            }
        }
    }
}
