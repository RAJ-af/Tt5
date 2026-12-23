package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.core.ALL_ADAPTIVE_CARD_TYPES
import com.example.core.ControlActionId
import com.example.core.DisciplineEvaluation
import com.example.core.InterfaceMode
import com.example.core.PermissionSnapshot
import com.example.core.PredictedRisk
import com.example.core.RiskSeverity
import com.example.core.StageStats
import com.example.core.StorageSnapshot
import com.example.core.WorkflowRunStep
import com.example.data.AuditEntry
import com.example.data.ChatMessage
import com.example.data.ConnectorState
import com.example.data.CreatorVideo
import com.example.data.ItachiTask
import com.example.data.MemoryRecord
import com.example.data.OfflineActionItem
import com.example.data.OwnerProfile
import com.example.data.PronunciationEntry
import com.example.data.SponsorDeal
import com.example.data.VideoConceptResult
import com.example.data.WorkflowRecord
import com.example.ui.TransientUiState
import com.example.ui.components.AdaptiveVisualCard
import com.example.ui.components.BriefingStartupOverlay
import com.example.core.CoreTheme
import com.example.ui.screens.ControlCenterScreen
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.MemoryTasksScreen
import com.example.ui.screens.MissionHomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.ItachiTheme
import com.example.voice.VoiceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ItachiScreenSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun onboardingScreen_rendersChipsAndCompletesProfile() {
        var saved: OwnerProfile? = null
        composeRule.setContent {
            ItachiTheme(darkTheme = true) {
                OnboardingScreen(
                    initialName = "Alex",
                    userId = "uid_test",
                    onComplete = { saved = it },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_launch_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(saved)
        assertEquals("Alex", saved?.displayName)
        assertEquals(0L, saved?.spendingLimitInr)
        assertEquals("ORIGINAL", saved?.coreTheme)
        assertTrue(saved?.onboardingComplete == true)
    }

    @Test
    fun briefingStartupOverlay_skipButtonTriggersFinish() {
        var finished = false
        composeRule.setContent {
            ItachiTheme(darkTheme = true) {
                BriefingStartupOverlay(
                    coreTheme = CoreTheme.ORIGINAL,
                    reducedMotion = true,
                    firestoreConnected = true,
                    voiceReady = true,
                    onFinished = { finished = true },
                )
            }
        }
        composeRule.onNodeWithTag("startup_skip_button").performClick()
        composeRule.waitForIdle()
        assertTrue(finished)
    }

    @Test
    fun missionHomeScreen_exercisesModesStopOverlayComposerAndDuplicateBlankKeys() {
        var selectedMode: InterfaceMode? = null
        var emergencyStops = 0
        var overlayOpened = 0
        var cleared = 0
        var submitted = ""
        var launchedAction: ControlActionId? = null
        var fixedRisk = ""

        val profile = OwnerProfile(userId = "u1", displayName = "Creator", timezone = "Asia/Kolkata", onboardingComplete = true)
        // Intentionally pass two blank-id messages to verify no LazyColumn duplicate-key crash.
        val messages = listOf(
            ChatMessage(id = "", role = "USER", text = "Hello"),
            ChatMessage(id = "", role = "ASSISTANT", text = "Ready", routingPath = "FAST", cardType = "FACT", cardTitle = "Status", cardItems = listOf("Item 1")),
        )
        val risks = listOf(
            PredictedRisk(
                id = "r1",
                title = "Low storage",
                evidence = "2.1 GB free",
                affectedWork = "4K exports",
                proposedSolution = "Clean exports",
                severity = RiskSeverity.CRITICAL,
                quickTaskTitle = "Free disk space",
            ),
        )

        composeRule.setContent {
            ItachiTheme(darkTheme = true) {
                MissionHomeScreen(
                    profile = profile,
                    tasks = listOf(ItachiTask(id = "", title = "T1"), ItachiTask(id = "", title = "T2")),
                    videos = listOf(CreatorVideo(id = "", title = "V1")),
                    sponsors = listOf(SponsorDeal(id = "", brand = "Acme", deliverable = "60s")),
                    messages = messages,
                    transient = TransientUiState(
                        activeMode = InterfaceMode.EXECUTION,
                        activeWorkflowSteps = listOf(WorkflowRunStep(1, "Open Studio", "SUCCEEDED")),
                    ),
                    voiceStatus = VoiceStatus(),
                    greeting = "Good afternoon, Creator.",
                    onSubmitCommand = { submitted = it },
                    onToggleVoice = {},
                    onStopAudio = {},
                    onToggleDeepMode = {},
                    onOpenOverlayPanel = { overlayOpened++ },
                    onClearChat = { cleared++ },
                    onCyclePresence = {},
                    onQuickAddTask = { fixedRisk = it },
                    risks = risks,
                    storage = StorageSnapshot(freeGb = 2.1, totalGb = 128.0),
                    onPlanDay = {},
                    onAnalyzeImage = { _, _ -> },
                    onSelectMode = { selectedMode = it },
                    onLaunchAction = { launchedAction = it },
                    onEmergencyStop = { emergencyStops++ },
                    emergencyHalted = false,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("header_emergency_stop_button").performClick()
        composeRule.onNodeWithTag("open_overlay_panel_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("clear_chat_button").performClick()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("mode_chip_focus"))
        composeRule.onNodeWithTag("mode_chip_focus").performScrollTo().performClick()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("control_action_open_youtube_studio"))
        composeRule.onNodeWithTag("control_action_open_youtube_studio").performScrollTo().performClick()
        composeRule.onNodeWithTag("command_input").performTextInput("status")
        composeRule.onNodeWithTag("send_command_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, emergencyStops)
        assertEquals(1, overlayOpened)
        assertEquals(1, cleared)
        assertEquals(InterfaceMode.FOCUS, selectedMode)
        assertEquals(ControlActionId.OPEN_YOUTUBE_STUDIO, launchedAction)
        assertEquals("status", submitted)
    }

    @Test
    fun creatorStudioScreen_switchesTabsAndOpensAllDialogsWithoutCrash() {
        composeRule.setContent {
            ItachiTheme(darkTheme = true) {
                CreatorStudioScreen(
                    videos = listOf(CreatorVideo(id = "", title = "Vid A", stage = "IDEA"), CreatorVideo(id = "", title = "Vid B", stage = "EDITING")),
                    sponsors = listOf(SponsorDeal(id = "", brand = "BrandX", deliverable = "Mid-roll", amountInr = 10000L, draftReply = "Thanks!")),
                    transient = TransientUiState(
                        generatedConcepts = listOf(VideoConceptResult("Idea 1", "Angle", "Payoff", "Cam", "4h", "None", "Script")),
                    ),
                    onAddVideo = { _, _, _, _, _ -> },
                    onAdvanceVideoStage = { _, _ -> },
                    onDeleteVideo = {},
                    onAddSponsor = { _, _, _, _, _ -> },
                    onUpdateSponsorStatus = { _, _, _ -> },
                    onAnalyzeSponsorThread = {},
                    onDeleteSponsor = {},
                    onResearchConcepts = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_video_fab").performClick()
        composeRule.onNodeWithText("New Pipeline Video").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("Sponsors").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("analyze_sponsor_thread_button").performClick()
        composeRule.onNodeWithText("Analyze Sponsor Thread").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithTag("add_sponsor_fab").performClick()
        composeRule.onNodeWithText("Log Sponsor Collaboration").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("Research").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("generate_concepts_button").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun memoryTasksScreen_switchesAll4TabsHandlesQueueAndDialogs() {
        var queuedPayload = ""
        var ranWorkflow = false
        composeRule.setContent {
            ItachiTheme(darkTheme = true) {
                MemoryTasksScreen(
                    tasks = listOf(ItachiTask(id = "", title = "Task A", status = "WAITING_FOR_APPROVAL", requiresApproval = true), ItachiTask(id = "", title = "Task B")),
                    memories = listOf(MemoryRecord(id = "", category = "DECISION", title = "Mem A", content = "Use Aperture default"), MemoryRecord(id = "", category = "VIDEO", title = "Mem B", content = "Audio check")),
                    workflows = listOf(WorkflowRecord(id = "", name = "Upload Prep", version = 1L, objective = "Verify export", steps = listOf("Check audio", "Upload draft"), verification = "Done")),
                    audits = listOf(AuditEntry(id = "", operation = "TEST", objective = "Check", trigger = "UI", result = "OK")),
                    transient = TransientUiState(),
                    onAddTask = { _, _, _, _, _ -> },
                    onTransitionTask = { _, _, _ -> },
                    onDeleteTask = {},
                    onAddMemory = { _, _, _, _, _ -> },
                    onCorrectMemory = { _, _, _ -> },
                    onDeleteMemory = {},
                    onImportDecisions = {},
                    onAddWorkflow = { _, _, _, _, _ -> },
                    onDeleteWorkflow = {},
                    onRunWorkflow = { ranWorkflow = true },
                    offlineQueue = listOf(OfflineActionItem(id = "oq-1", idempotencyKey = "oq-1", payload = "Sync script")),
                    onEnqueueOffline = { queuedPayload = it },
                    onReplayOffline = {},
                    onDeleteOffline = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_task_fab").performClick()
        composeRule.onNodeWithText("Create Task").assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()

        composeRule.onNodeWithText("Memory").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_memory_button").performClick()
        composeRule.onNodeWithText("Import Assistant Decisions").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("Flows").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_queue_input").performTextInput("Draft caption")
        composeRule.onNodeWithTag("offline_queue_add_button").performClick()
        composeRule.onNodeWithText("Run").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Draft caption", queuedPayload)
        assertTrue(ranWorkflow)

        composeRule.onNodeWithText("Audit").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("TEST").assertIsDisplayed()
    }

    @Test
    fun controlCenterScreen_exercisesGuardianOverlayDisclosureDisciplineAuditionExportErase() {
        var stops = 0
        var simulated = false
        var exported = false
        var syncRequested = false

        composeRule.setContent {
            ItachiTheme(darkTheme = true) {
                ControlCenterScreen(
                    profile = OwnerProfile(userId = "u1", displayName = "Creator", timezone = "Asia/Kolkata", onboardingComplete = true),
                    pronunciations = listOf(PronunciationEntry(id = "p1", term = "Itachi", spokenAs = "Ee-tah-chee")),
                    transient = TransientUiState(
                        disciplineSimulation = DisciplineEvaluation(true, "Contextual", "Test rationale", "Return to Studio"),
                    ),
                    voiceStatus = VoiceStatus(),
                    userEmail = "creator@example.com",
                    onUpdateProfile = { _, _ -> },
                    onAddPronunciation = { _, _, _ -> },
                    onDeletePronunciation = {},
                    onSimulateDiscipline = { _, _, _, _ -> simulated = true },
                    onExportJson = { exported = true },
                    onDismissExport = {},
                    onSignOut = {},
                    onDeleteAllData = {},
                    onAuditionVoice = { _, _ -> },
                    permissions = PermissionSnapshot(micGranted = true, notificationsGranted = false, overlayGranted = false),
                    emergencyHalted = false,
                    lastStopReason = "",
                    bubbleRunning = false,
                    connectorStates = listOf(ConnectorState(id = "gmail", connectorId = "gmail", authStatus = "UNAUTHENTICATED")),
                    stageStats = listOf(StageStats("FAST", 2, 100L, 200L, 0, 0)),
                    onEmergencyStop = { stops++ },
                    onResumeFromHalt = {},
                    onRequestNotifications = {},
                    onToggleBubble = {},
                    onRequestOverlaySettings = {},
                    onScheduleBriefings = {},
                    onTestBriefingNow = {},
                    onAuthorizeAndSyncWorkspace = { syncRequested = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("guardian_emergency_stop_button"))
        composeRule.onNodeWithTag("guardian_emergency_stop_button").performClick()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("floating_bubble_switch"))
        composeRule.onNodeWithTag("floating_bubble_switch").performClick()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("simulate_discipline_button"))
        composeRule.onNodeWithTag("simulate_discipline_button").performClick()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("sync_workspace_oauth_button"))
        composeRule.onNodeWithTag("sync_workspace_oauth_button").performClick()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("export_json_button"))
        composeRule.onNodeWithTag("export_json_button").performClick()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("delete_all_data_button"))
        composeRule.onNodeWithTag("delete_all_data_button").performClick()
        composeRule.onNodeWithText("Erase All Cloud Data?").assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()

        assertEquals(1, stops)
        assertTrue(simulated)
        assertTrue(syncRequested)
        assertTrue(exported)
    }

    @Test
    fun all13AdaptiveVisualCards_renderWithoutCrash() {
        composeRule.setContent {
            ItachiTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ALL_ADAPTIVE_CARD_TYPES.filter { it != "NONE" }.forEach { type ->
                        AdaptiveVisualCard(
                            cardType = type,
                            title = "$type Sample",
                            subtitle = "Subtitle",
                            items = listOf("Line 1", "Line 2"),
                            modelName = "gemini-4-hydrogen",
                            latencyMs = 450L,
                            suggestedTaskTitle = "Verify $type",
                            onCreateSuggestedTask = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("CODE Sample").assertExists()
        composeRule.onNodeWithText("MAP_ROUTE Sample").assertExists()
    }

    @Test
    fun checklistCard_hidesWhenEmptyAndShowsItemsWhenPresent() {
        composeRule.setContent {
            ItachiTheme(darkTheme = true) {
                Column {
                    AdaptiveVisualCard(
                        cardType = "CHECKLIST",
                        title = "Empty Checklist Should Hide",
                        subtitle = "",
                        items = emptyList(),
                        modelName = "deterministic-router",
                        latencyMs = 10L,
                    )
                    AdaptiveVisualCard(
                        cardType = "CHECKLIST",
                        title = "Task Queued",
                        subtitle = "Added to Tasks",
                        items = listOf("Record audio intro"),
                        modelName = "deterministic-router",
                        latencyMs = 12L,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Empty Checklist Should Hide").assertDoesNotExist()
        composeRule.onNodeWithText("Task Queued").assertIsDisplayed()
        composeRule.onNodeWithText("Record audio intro").assertIsDisplayed()
    }
}
