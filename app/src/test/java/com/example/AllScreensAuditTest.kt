package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.core.CoreTheme
import com.example.core.OpticalCoreState
import com.example.core.PermissionSnapshot
import com.example.data.OwnerProfile
import com.example.mcp.McpServerConfig
import com.example.mcp.McpServerState
import com.example.mcp.McpServerStatus
import com.example.mcp.McpToolInfo
import com.example.ui.TransientUiState
import com.example.ui.components.AdaptiveVisualCard
import com.example.ui.components.GeminiLiveVoiceCard
import com.example.ui.components.McpServersCard
import com.example.ui.components.OpticalCore
import com.example.ui.screens.MissionHomeScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.theme.ItachiTheme
import com.example.voice.LiveVoiceState
import com.example.voice.LiveVoiceStatus
import com.example.voice.VoiceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AllScreensAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun permissionsScreen_rendersLightAndFiresActions() {
        var backTapped = false
        var micTapped = false
        var calTapped = false
        var notifTapped = false
        var overlayTapped = false

        composeRule.setContent {
            ItachiTheme(darkTheme = false) {
                PermissionsScreen(
                    permissions = PermissionSnapshot(
                        micGranted = true,
                        calendarGranted = false,
                        notificationsGranted = false,
                        overlayGranted = false,
                        notificationListenerGranted = false,
                    ),
                    onBack = { backTapped = true },
                    onRequestMic = { micTapped = true },
                    onRequestCalendar = { calTapped = true },
                    onRequestNotifications = { notifTapped = true },
                    onRequestOverlaySettings = { overlayTapped = true },
                    onOpenNotificationAccessSettings = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Permissions").assertIsDisplayed()
        composeRule.onNodeWithTag("permissions_back_button").performClick()
        composeRule.onNodeWithTag("perm_mic_button").performClick()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("perm_calendar_button"))
        composeRule.onNodeWithTag("perm_calendar_button").performClick()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("perm_notifications_button"))
        composeRule.onNodeWithTag("perm_notifications_button").performClick()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("perm_overlay_button"))
        composeRule.onNodeWithTag("perm_overlay_button").performClick()

        assertTrue(backTapped)
        assertTrue(micTapped)
        assertTrue(calTapped)
        assertTrue(notifTapped)
        assertTrue(overlayTapped)
    }

    @Test
    fun geminiLiveVoiceCard_allowsSelectionAndPreview() {
        var selected = ""
        var previewed = ""
        var toggled: Boolean? = null

        composeRule.setContent {
            ItachiTheme(darkTheme = true) {
                GeminiLiveVoiceCard(
                    liveStatus = LiveVoiceStatus(
                        state = LiveVoiceState.FALLBACK_TTS,
                        selectedVoice = "Aoede",
                        liveEnabled = true,
                        lastError = "App Check token invalid",
                        interruptionCount = 2,
                    ),
                    onToggleLiveEnabled = { toggled = it },
                    onSelectVoice = { selected = it },
                    onPreviewVoice = { previewed = it },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Gemini Live Voice").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_option_kore").performClick()
        composeRule.onNodeWithTag("preview_live_voice_button").performClick()
        composeRule.onNodeWithTag("live_voice_toggle").performClick()

        assertEquals("Kore", selected)
        assertEquals("Aoede", previewed)
        assertEquals(false, toggled)
    }

    @Test
    fun mcpServersCard_validatesUrlAndAddsServer() {
        var addedName = ""
        var addedUrl = ""

        composeRule.setContent {
            ItachiTheme(darkTheme = false) {
                McpServersCard(
                    servers = listOf(
                        McpServerState(
                            config = McpServerConfig("s1", "DocsMCP", "https://docs.example.com/mcp", true),
                            status = McpServerStatus.CONNECTED,
                            tools = listOf(
                                McpToolInfo("s1", "DocsMCP", "docs", "search_docs", "Search docs", requiresConfirmation = false),
                                McpToolInfo("s1", "DocsMCP", "docs", "delete_doc", "Delete doc", requiresConfirmation = true),
                            ),
                        )
                    ),
                    onAddServer = { name, url ->
                        addedName = name
                        addedUrl = url
                    },
                    onRefreshServer = {},
                    onToggleServer = { _, _ -> },
                    onRemoveServer = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("DocsMCP").assertIsDisplayed()
        composeRule.onNodeWithText("CONNECTED · 2 TOOLS").assertIsDisplayed()

        composeRule.onNodeWithTag("add_mcp_server_button").performClick()
        composeRule.onNodeWithTag("mcp_url_input").performTextInput("ftp://bad.example.com")
        composeRule.onNodeWithTag("mcp_save_server_button").performClick()
        composeRule.onNodeWithText("Only https:// or http:// MCP server URLs are allowed.").assertIsDisplayed()

        composeRule.onNodeWithTag("mcp_name_input").performTextInput("WeatherMCP")
        composeRule.onNodeWithTag("mcp_url_input").performTextClearance()
        composeRule.onNodeWithTag("mcp_url_input").performTextInput("https://weather.example.com/mcp")
        composeRule.onNodeWithTag("mcp_save_server_button").performClick()
        assertEquals("WeatherMCP", addedName)
        assertEquals("https://weather.example.com/mcp", addedUrl)
    }

    @Test
    fun missionHomeScreen_lightThemeShowsLiveTranscriptAndThemeToggle() {
        var themeToggled = false
        var permissionsOpened = false

        composeRule.setContent {
            ItachiTheme(darkTheme = false) {
                MissionHomeScreen(
                    profile = OwnerProfile(userId = "u1", displayName = "Creator", darkTheme = false, onboardingComplete = true),
                    tasks = emptyList(),
                    videos = emptyList(),
                    sponsors = emptyList(),
                    messages = emptyList(),
                    transient = TransientUiState(),
                    voiceStatus = VoiceStatus(),
                    liveVoiceStatus = LiveVoiceStatus(
                        state = LiveVoiceState.SPEAKING,
                        selectedVoice = "Aoede",
                        inputTranscript = "Aaj ka weather batao",
                        outputTranscript = "Dilli mein aaj 28 degree aur saaf mausam hai.",
                    ),
                    greeting = "Good afternoon, Creator.",
                    onSubmitCommand = {},
                    onToggleVoice = {},
                    onStopAudio = {},
                    onToggleDeepMode = {},
                    onOpenOverlayPanel = {},
                    onClearChat = {},
                    onCyclePresence = {},
                    onQuickAddTask = {},
                    risks = emptyList(),
                    storage = null,
                    onPlanDay = {},
                    onAnalyzeImage = { _, _ -> },
                    onSelectMode = {},
                    onLaunchAction = {},
                    onEmergencyStop = {},
                    emergencyHalted = false,
                    connectedMcpCount = 1,
                    onToggleDarkTheme = { themeToggled = true },
                    onOpenPermissions = { permissionsOpened = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("live_transcript_card"))
        composeRule.onNodeWithTag("live_transcript_card").assertIsDisplayed()
        composeRule.onNodeWithText("You: Aaj ka weather batao").assertIsDisplayed()
        composeRule.onNodeWithText("Ira: Dilli mein aaj 28 degree aur saaf mausam hai.").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_theme_button").performClick()
        composeRule.onNodeWithTag("open_permissions_button").performClick()

        assertTrue(themeToggled)
        assertTrue(permissionsOpened)
    }

    @Test
    fun opticalCoreAndMcpResultCard_renderAllStatesInLightTheme() {
        composeRule.setContent {
            ItachiTheme(darkTheme = false) {
                Column {
                    Row {
                        OpticalCore(CoreTheme.ORIGINAL, OpticalCoreState.LISTENING, reducedMotion = true)
                        OpticalCore(CoreTheme.ORIGINAL, OpticalCoreState.FAST_THINKING, reducedMotion = true)
                        OpticalCore(CoreTheme.ORIGINAL, OpticalCoreState.SPEAKING, reducedMotion = true)
                        OpticalCore(CoreTheme.ORIGINAL, OpticalCoreState.INTERRUPTED, reducedMotion = true)
                    }
                    AdaptiveVisualCard(
                        cardType = "MCP_RESULT",
                        title = "DocsMCP · search_docs",
                        subtitle = "MCP Verified · untrusted external data",
                        items = listOf("Result line 1"),
                        modelName = "gemini-3.5-flash-lite",
                        latencyMs = 310L,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("DocsMCP · search_docs").assertIsDisplayed()
        composeRule.onNodeWithText("Result line 1").assertIsDisplayed()
    }
}
