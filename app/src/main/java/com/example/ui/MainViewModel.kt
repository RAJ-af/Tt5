package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AutonomyMode
import com.example.core.ControlActionEngine
import com.example.core.ControlActionId
import com.example.core.CoreTheme
import com.example.core.DisciplineEvaluation
import com.example.core.DisciplineEvaluator
import com.example.core.DisciplineMode
import com.example.core.FastCommandResult
import com.example.core.FastPathRouter
import com.example.core.GuardianBus
import com.example.core.InterfaceMode
import com.example.core.OpticalCoreState
import com.example.core.PermissionDecision
import com.example.core.PredictEngine
import com.example.core.PresenceMode
import com.example.core.ResourceProfile
import com.example.core.SoundCue
import com.example.core.SoundEngine
import com.example.core.StorageSnapshot
import com.example.core.VoiceLanguage
import com.example.core.WorkflowRunStep
import com.example.core.safeEnum
import com.example.data.AuditEntry
import com.example.data.ChatMessage
import com.example.data.ConnectorState
import com.example.data.CortexAiEngine
import com.example.data.CreatorVideo
import com.example.data.ItachiRepository
import com.example.data.ItachiTask
import com.example.data.MemoryRecord
import com.example.data.NexusWorkspaceClient
import com.example.data.OfflineActionItem
import com.example.data.OwnerProfile
import com.example.data.PronunciationEntry
import com.example.data.SponsorDeal
import com.example.data.TelemetrySample
import com.example.data.VideoConceptResult
import com.example.data.WorkflowRecord
import com.example.mcp.McpManager
import com.example.mcp.McpServerState
import com.example.service.BriefingScheduler
import com.example.service.FloatingBubbleService
import com.example.tools.IraToolDeclarations
import com.example.tools.IraToolExecutor
import com.example.tools.PendingToolConfirmation
import com.example.voice.IraLiveVoiceEngine
import com.example.voice.LiveVoiceStatus
import com.example.voice.VoiceEngine
import com.example.voice.VoiceStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "MainViewModel"

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Ready<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

data class TransientUiState(
    val coreState: OpticalCoreState = OpticalCoreState.IDLE,
    val aiBusy: Boolean = false,
    val forceDeepMode: Boolean = false,
    val startupFinished: Boolean = false,
    val statusBanner: String? = null,
    val errorBanner: String? = null,
    val lastLatencyMs: Long = 0L,
    val lastModelUsed: String = "",
    val lastSuggestedTask: String = "",
    val generatedConcepts: List<VideoConceptResult> = emptyList(),
    val conceptsBusy: Boolean = false,
    val sponsorAnalysisBusy: Boolean = false,
    val memoryImportBusy: Boolean = false,
    val exportedJsonPreview: String? = null,
    val disciplineSimulation: DisciplineEvaluation? = null,
    val requestedNavIndex: Int? = null,
    val overlaySheetOpen: Boolean = false,
    val storageSnapshot: StorageSnapshot? = null,
    val activeMode: InterfaceMode = InterfaceMode.MISSION,
    val activeWorkflowSteps: List<WorkflowRunStep> = emptyList(),
    val workspaceSyncBusy: Boolean = false,
    val aiReady: Boolean? = null,
    val aiStatusText: String = "Checking Gemini…",
    val aiError: String? = null,
    val pendingToolConfirmation: PendingToolConfirmation? = null,
    val requestCalendarPermission: Boolean = false,
    val requestNotificationAccess: Boolean = false,
)

class MainViewModel(
    private val repository: ItachiRepository,
    private val currentUserId: String,
    appContext: Context,
) : ViewModel() {

    private val appCtx = appContext.applicationContext
    private val cortex = CortexAiEngine()
    private val soundEngine = SoundEngine()
    private val voiceEngine = VoiceEngine(appCtx)
    private val liveVoiceEngine = IraLiveVoiceEngine(appCtx)
    private val mcpManager = McpManager(appCtx)
    private val toolExecutor = IraToolExecutor(
        context = appCtx,
        repository = repository,
        tasksProvider = ::currentTasks,
        memoriesProvider = ::currentMemories,
        mcpManager = mcpManager,
    )

    val voiceStatus: StateFlow<VoiceStatus> = voiceEngine.status
    val liveVoiceStatus: StateFlow<LiveVoiceStatus> = liveVoiceEngine.status
    val mcpServers: StateFlow<List<McpServerState>> = mcpManager.servers

    private val _transient = MutableStateFlow(TransientUiState())
    val transient: StateFlow<TransientUiState> = _transient.asStateFlow()

    init {
        refreshStorage()
        checkGeminiStatus()
        viewModelScope.launch { mcpManager.refreshAll() }
    }

    fun checkGeminiStatus() {
        _transient.value = _transient.value.copy(
            aiReady = null,
            aiStatusText = "Checking ${CortexAiEngine.MODEL_LITE}…",
            aiError = null,
        )
        viewModelScope.launch {
            val res = cortex.checkConnectivity()
            res.fold(
                onSuccess = { check ->
                    if (check.isPrimary) {
                        _transient.value = _transient.value.copy(
                            aiReady = true,
                            aiStatusText = "Online · ${check.modelName} (${check.latencyMs}ms)",
                            aiError = null,
                            lastModelUsed = check.modelName,
                            lastLatencyMs = check.latencyMs,
                        )
                        repository.recordTelemetry("FAST", check.modelName, check.latencyMs, "OK")
                    } else {
                        _transient.value = _transient.value.copy(
                            aiReady = true,
                            aiStatusText = "Fallback · ${check.modelName} (${check.latencyMs}ms)",
                            aiError = "Default ${CortexAiEngine.MODEL_LITE} failed: ${check.fallbackReason ?: "unavailable"}",
                            lastModelUsed = check.modelName,
                            lastLatencyMs = check.latencyMs,
                        )
                        repository.recordTelemetry("DEEP", check.modelName, check.latencyMs, "FALLBACK")
                    }
                },
                onFailure = { err ->
                    val message = err.localizedMessage?.take(300)
                        ?: err::class.simpleName
                        ?: "Gemini connectivity check failed"
                    _transient.value = _transient.value.copy(
                        aiReady = false,
                        aiStatusText = "Unavailable (primary & fallback failed)",
                        aiError = message,
                    )
                    repository.recordTelemetry("DEEP", "gemini-check", 0L, "ERROR")
                },
            )
        }
    }

    fun refreshStorage() {
        viewModelScope.launch {
            val snap = withContext(Dispatchers.IO) { PredictEngine.readDeviceStorage() }
            _transient.value = _transient.value.copy(storageSnapshot = snap)
        }
    }

    val profileState: StateFlow<DataState<OwnerProfile?>> =
        repository.observeProfile(currentUserId).toDataState()

    val tasksState: StateFlow<DataState<List<ItachiTask>>> =
        repository.observeTasks(currentUserId).toDataState()

    val memoriesState: StateFlow<DataState<List<MemoryRecord>>> =
        repository.observeMemories(currentUserId).toDataState()

    val videosState: StateFlow<DataState<List<CreatorVideo>>> =
        repository.observeVideos(currentUserId).toDataState()

    val sponsorsState: StateFlow<DataState<List<SponsorDeal>>> =
        repository.observeSponsors(currentUserId).toDataState()

    val messagesState: StateFlow<DataState<List<ChatMessage>>> =
        repository.observeMessages(currentUserId).toDataState()

    val auditsState: StateFlow<DataState<List<AuditEntry>>> =
        repository.observeAuditLogs(currentUserId).toDataState()

    val pronunciationsState: StateFlow<DataState<List<PronunciationEntry>>> =
        repository.observePronunciations(currentUserId).toDataState()

    val workflowsState: StateFlow<DataState<List<WorkflowRecord>>> =
        repository.observeWorkflows(currentUserId).toDataState()

    val offlineQueueState: StateFlow<DataState<List<OfflineActionItem>>> =
        repository.observeOfflineQueue(currentUserId).toDataState()

    val telemetryState: StateFlow<DataState<List<TelemetrySample>>> =
        repository.observeTelemetry(currentUserId).toDataState()

    val connectorStates: StateFlow<DataState<List<ConnectorState>>> =
        repository.observeConnectorStates(currentUserId).toDataState()

    private fun <T> Flow<T>.toDataState(): StateFlow<DataState<T>> =
        this.map<T, DataState<T>> { DataState.Ready(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error", root)
                emit(DataState.Error(root.message ?: "Sync error"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataState.Loading,
            )

    private fun currentProfile(): OwnerProfile =
        (profileState.value as? DataState.Ready)?.data
            ?: OwnerProfile(userId = currentUserId, timezone = TimeZone.getDefault().id)

    private fun currentTasks(): List<ItachiTask> =
        (tasksState.value as? DataState.Ready)?.data.orEmpty()

    private fun currentMemories(): List<MemoryRecord> =
        (memoriesState.value as? DataState.Ready)?.data.orEmpty()

    private fun currentVideos(): List<CreatorVideo> =
        (videosState.value as? DataState.Ready)?.data.orEmpty()

    private fun currentSponsors(): List<SponsorDeal> =
        (sponsorsState.value as? DataState.Ready)?.data.orEmpty()

    private fun currentPronunciations(): List<PronunciationEntry> =
        (pronunciationsState.value as? DataState.Ready)?.data.orEmpty()

    private fun currentWorkflows(): List<WorkflowRecord> =
        (workflowsState.value as? DataState.Ready)?.data.orEmpty()

    fun markStartupFinished() {
        _transient.value = _transient.value.copy(startupFinished = true)
        val p = currentProfile()
        viewModelScope.launch {
            soundEngine.play(SoundCue.OPTICAL_LOCK, p.soundEnabled, safeEnum(p.presenceMode, PresenceMode.NORMAL))
        }
    }

    fun clearBanners() {
        _transient.value = _transient.value.copy(statusBanner = null, errorBanner = null)
    }

    fun clearRequestedNav() {
        _transient.value = _transient.value.copy(requestedNavIndex = null)
    }

    fun setOverlaySheetOpen(open: Boolean) {
        _transient.value = _transient.value.copy(overlaySheetOpen = open)
    }

    fun toggleForceDeepMode() {
        val next = !_transient.value.forceDeepMode
        _transient.value = _transient.value.copy(
            forceDeepMode = next,
            coreState = if (next) OpticalCoreState.DEEP_REASONING else OpticalCoreState.IDLE,
            statusBanner = if (next) "Deep mode enabled (${CortexAiEngine.MODEL_DEEP})" else "Default fast mode (${CortexAiEngine.MODEL_LITE})",
        )
        val p = currentProfile()
        viewModelScope.launch {
            soundEngine.play(
                if (next) SoundCue.DEEP_PULSE else SoundCue.OPTICAL_LOCK,
                p.soundEnabled,
                safeEnum(p.presenceMode, PresenceMode.NORMAL),
            )
        }
    }

    fun completeOnboarding(profile: OwnerProfile) {
        viewModelScope.launch {
            val res = repository.saveInitialProfile(profile.copy(onboardingComplete = true, userId = currentUserId))
            if (res.isSuccess) {
                repository.logAudit(
                    trigger = "ONBOARDING",
                    objective = "Initialize owner routine and safety defaults",
                    permissionDecision = PermissionDecision.ALLOWED.name,
                    operation = "INIT_PROFILE",
                    target = "users/$currentUserId",
                    result = "Profile saved",
                    verificationEvidence = "Timezone ${profile.timezone}, Autonomy ${profile.autonomyMode}, Limit INR ${profile.spendingLimitInr}",
                )
                soundEngine.play(SoundCue.STARTUP_WAKE, profile.soundEnabled, PresenceMode.NORMAL)
            } else {
                _transient.value = _transient.value.copy(errorBanner = "Failed to save setup: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun updateProfile(fields: Map<String, Any>, banner: String? = null) {
        viewModelScope.launch {
            val res = repository.updateProfileFields(fields)
            if (res.isSuccess && banner != null) {
                _transient.value = _transient.value.copy(statusBanner = banner)
            } else if (res.isFailure) {
                _transient.value = _transient.value.copy(errorBanner = res.exceptionOrNull()?.localizedMessage ?: "Update failed")
            }
        }
    }

    fun buildDailyGreeting(): String {
        val p = currentProfile()
        val hour = SimpleDateFormat("H", Locale.getDefault()).format(Date()).toIntOrNull() ?: 12
        val part = when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
        val activeTasks = currentTasks().count { it.status !in listOf("SUCCEEDED", "CANCELLED") }
        val urgent = currentTasks().count { it.priority == "URGENT" && it.status !in listOf("SUCCEEDED", "CANCELLED") }
        val pendingSponsors = currentSponsors().count { it.paymentStatus != "CONFIRMED_PAID" }
        return "$part, ${p.displayName}. $activeTasks open task(s) ($urgent urgent), $pendingSponsors active sponsor item(s)."
    }

    fun submitCommand(rawInput: String) {
        val input = rawInput.trim()
        if (input.isBlank()) return
        val profile = currentProfile()
        val presence = safeEnum(profile.presenceMode, PresenceMode.NORMAL)
        val lang = safeEnum(profile.language, VoiceLanguage.HINGLISH)

        viewModelScope.launch {
            val corrId = ItachiRepository.newCorrelationId()
            // 1. Handle pure local app UI/settings switches immediately (zero network cost)
            when (val fast = FastPathRouter.classify(input)) {
                is FastCommandResult.SwitchPresence -> {
                    repository.addMessage("USER", input, "FAST")
                    repository.updateProfileFields(mapOf("presenceMode" to fast.mode.name))
                    val reply = "Presence switched to ${fast.mode.label}." +
                        if (fast.mode.suppressSpeech) " Proactive audio is muted." else " Voice briefings resumed."
                    repository.addMessage("ASSISTANT", reply, "FAST", "deterministic-router", 4L)
                    repository.logAudit("COMMAND", "Switch presence mode", "ALLOWED", "SET_PRESENCE", fast.mode.name, "Verified", "Profile updated", corrId)
                    _transient.value = _transient.value.copy(coreState = OpticalCoreState.VERIFIED, statusBanner = reply)
                    if (!fast.mode.suppressSpeech) {
                        soundEngine.play(SoundCue.VERIFIED_OK, profile.soundEnabled, fast.mode)
                        voiceEngine.speak(reply, profile.voiceEnabled, fast.mode, lang, currentPronunciations())
                    }
                    return@launch
                }
                is FastCommandResult.SwitchCoreTheme -> {
                    repository.addMessage("USER", input, "FAST")
                    repository.updateProfileFields(mapOf("coreTheme" to fast.theme.name))
                    val reply = "Optical core set to ${fast.theme.label}. Note: visual mode never implies an unavailable model."
                    repository.addMessage("ASSISTANT", reply, "FAST", "deterministic-router", 5L)
                    repository.logAudit("COMMAND", "Switch optical core theme", "ALLOWED", "SET_CORE_THEME", fast.theme.name, "Verified", "Core visual updated", corrId)
                    _transient.value = _transient.value.copy(coreState = OpticalCoreState.VERIFIED, statusBanner = reply)
                    soundEngine.play(SoundCue.OPTICAL_LOCK, profile.soundEnabled, presence)
                    return@launch
                }
                is FastCommandResult.SwitchDiscipline -> {
                    repository.addMessage("USER", input, "FAST")
                    repository.updateProfileFields(mapOf("disciplineMode" to fast.mode.name))
                    val reply = "Discipline protocol set to ${fast.mode.label}."
                    repository.addMessage("ASSISTANT", reply, "FAST", "deterministic-router", 4L)
                    _transient.value = _transient.value.copy(statusBanner = reply)
                    return@launch
                }
                is FastCommandResult.ToggleTheme -> {
                    repository.addMessage("USER", input, "FAST")
                    repository.updateProfileFields(mapOf("darkTheme" to fast.dark))
                    repository.addMessage("ASSISTANT", if (fast.dark) "Switched to graphite dark theme." else "Switched to ice light theme.", "FAST", "deterministic-router", 3L)
                    return@launch
                }
                is FastCommandResult.OpenDestination -> {
                    repository.addMessage("USER", input, "FAST")
                    _transient.value = _transient.value.copy(requestedNavIndex = fast.index, statusBanner = "Opening ${fast.label}")
                    return@launch
                }
                else -> Unit
            }

            // 2. Gemini function-calling path (flash-lite by default; Deep model ONLY when Deep mode toggle is ON)
            val forceDeep = _transient.value.forceDeepMode
            _transient.value = _transient.value.copy(
                aiBusy = true,
                errorBanner = null,
                coreState = if (forceDeep) OpticalCoreState.DEEP_REASONING else OpticalCoreState.FAST_THINKING,
            )
            soundEngine.play(if (forceDeep) SoundCue.DEEP_PULSE else SoundCue.FAST_PING, profile.soundEnabled, presence)
            repository.addMessage("USER", input, if (forceDeep) "DEEP" else "FAST")

            try {
                val contextSummary = buildOwnerContextSnapshot(profile)
                val loopRes = cortex.askIraWithTools(
                    userPrompt = input,
                    contextSummary = contextSummary,
                    languagePreference = lang.label,
                    forceDeep = forceDeep,
                    toolExecutor = toolExecutor,
                    extraDeclarations = mcpManager.asFunctionDeclarations(),
                )
                val card = loopRes.card
                repository.addMessage(
                    role = "ASSISTANT",
                    text = loopRes.replyText,
                    routingPath = if (loopRes.isDeepPath) "DEEP" else "FAST",
                    modelName = loopRes.modelUsed,
                    latencyMs = loopRes.latencyMs,
                    cardType = card?.cardType ?: "NONE",
                    cardTitle = card?.cardTitle.orEmpty(),
                    cardSubtitle = card?.cardSubtitle.orEmpty(),
                    cardItems = card?.cardItems.orEmpty(),
                )
                repository.incrementTelemetry(loopRes.isDeepPath)
                val fallbackNote = loopRes.fallbackReason
                val toolsSummary = loopRes.toolResults.joinToString(", ") { "${it.toolName}:${it.status}" }
                    .ifBlank { "no-tool" }
                repository.recordTelemetry(
                    stage = if (loopRes.isDeepPath) "DEEP" else "FAST",
                    modelName = loopRes.modelUsed,
                    latencyMs = loopRes.latencyMs,
                    outcome = if (fallbackNote != null) "FALLBACK" else "OK",
                )
                repository.logAudit(
                    trigger = "IRA_TOOL_QUERY",
                    objective = input.take(140),
                    permissionDecision = if (loopRes.pendingConfirmation != null) PermissionDecision.APPROVAL_REQUIRED.name else PermissionDecision.ALLOWED.name,
                    operation = "GEMINI_FUNCTION_CALL",
                    target = toolsSummary.take(180),
                    result = if (fallbackNote != null) "Fallback in ${loopRes.latencyMs}ms" else "Completed in ${loopRes.latencyMs}ms",
                    verificationEvidence = fallbackNote ?: toolsSummary,
                    correlationId = corrId,
                )
                val hasUnverified = loopRes.toolResults.any { it.status == "dispatched_unverified" || it.status == "needs_permission" || it.status == "error" }
                _transient.value = _transient.value.copy(
                    aiBusy = false,
                    coreState = if (fallbackNote != null || loopRes.pendingConfirmation != null || hasUnverified) {
                        OpticalCoreState.WARNING
                    } else {
                        OpticalCoreState.VERIFIED
                    },
                    lastLatencyMs = loopRes.latencyMs,
                    lastModelUsed = loopRes.modelUsed,
                    pendingToolConfirmation = loopRes.pendingConfirmation,
                    requestCalendarPermission = loopRes.needsCalendarPermission,
                    requestNotificationAccess = loopRes.needsNotificationPermission,
                    aiStatusText = if (fallbackNote != null) {
                        "Fallback · ${loopRes.modelUsed} (${loopRes.latencyMs}ms)"
                    } else {
                        "Online · ${loopRes.modelUsed} (${loopRes.latencyMs}ms)"
                    },
                    aiError = fallbackNote,
                    statusBanner = if (fallbackNote != null) "Answered by fallback (${loopRes.modelUsed}): $fallbackNote" else null,
                )
                soundEngine.play(
                    if (loopRes.pendingConfirmation != null) SoundCue.FAST_PING else SoundCue.VERIFIED_OK,
                    profile.soundEnabled,
                    presence,
                )
                voiceEngine.speak(loopRes.replyText, profile.voiceEnabled, presence, lang, currentPronunciations())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Ira function-calling request failed", e)
                val aiMsg = e.localizedMessage ?: "AI reasoning failed. Verify App Check & connectivity."
                // 3. Offline fallback: keep critical YouTube/Google/App/Task intents working even if AI or App Check fails.
                if (tryOfflineFallbackIntent(input, profile, presence, lang, corrId, aiMsg)) {
                    return@launch
                }
                _transient.value = _transient.value.copy(
                    aiBusy = false,
                    coreState = OpticalCoreState.WARNING,
                    errorBanner = aiMsg,
                )
                repository.recordTelemetry(
                    stage = if (forceDeep) "DEEP" else "FAST",
                    modelName = "error",
                    latencyMs = 0L,
                    outcome = "ERROR",
                )
                soundEngine.play(SoundCue.ERROR_TONE, profile.soundEnabled, presence)
                repository.logAudit(
                    trigger = "IRA_TOOL_QUERY",
                    objective = input.take(140),
                    permissionDecision = PermissionDecision.ALLOWED.name,
                    operation = "GEMINI_FUNCTION_CALL",
                    result = "Failed: ${aiMsg.take(180)}",
                    correlationId = corrId,
                )
            }
        }
    }

    private suspend fun tryOfflineFallbackIntent(
        input: String,
        profile: OwnerProfile,
        presence: PresenceMode,
        lang: VoiceLanguage,
        corrId: String,
        aiError: String,
    ): Boolean {
        val fast = FastPathRouter.classify(input)
        val (opName, res) = when (fast) {
            is FastCommandResult.YouTubeSearch ->
                "YOUTUBE_SEARCH" to ControlActionEngine.openYouTubeSearch(appCtx, fast.query)
            is FastCommandResult.GoogleSearch ->
                "GOOGLE_SEARCH" to ControlActionEngine.openGoogleSearch(appCtx, fast.query)
            is FastCommandResult.OpenApp ->
                "OPEN_APP" to ControlActionEngine.openInstalledApp(appCtx, fast.appName)
            else -> return false
        }
        val honestReply = if (res.succeeded) {
            "${res.evidence} (Ran via offline fallback because Gemini failed: ${aiError.take(100)}. Cannot verify inside target app.)"
        } else {
            "${res.evidence} (Gemini also failed: ${aiError.take(100)})"
        }
        _transient.value = _transient.value.copy(
            aiBusy = false,
            coreState = OpticalCoreState.WARNING,
            statusBanner = if (res.succeeded) honestReply else null,
            errorBanner = if (!res.succeeded) honestReply else null,
        )
        soundEngine.play(if (res.succeeded) SoundCue.VERIFIED_OK else SoundCue.ERROR_TONE, profile.soundEnabled, presence)
        voiceEngine.speak(res.evidence, profile.voiceEnabled, presence, lang, currentPronunciations())
        viewModelScope.launch {
            runCatching {
                repository.addMessage("ASSISTANT", honestReply, "FAST", "offline-intent-fallback", 1L)
                repository.recordTelemetry("CONTROL", opName, 1L, if (res.succeeded) "FALLBACK" else "ERROR")
                repository.logAudit(
                    "OFFLINE_FALLBACK", input.take(140),
                    if (GuardianBus.emergencyHalted.value) PermissionDecision.BLOCKED_BY_MODE.name else PermissionDecision.ALLOWED.name,
                    opName, res.target, if (res.succeeded) "Dispatched (unverified)" else "Failed", honestReply, corrId,
                )
            }
        }
        return true
    }

    fun approvePendingToolConfirmation() {
        val pending = _transient.value.pendingToolConfirmation ?: return
        _transient.value = _transient.value.copy(pendingToolConfirmation = null, aiBusy = true)
        val profile = currentProfile()
        val presence = safeEnum(profile.presenceMode, PresenceMode.NORMAL)
        val lang = safeEnum(profile.language, VoiceLanguage.HINGLISH)
        viewModelScope.launch {
            val res = toolExecutor.execute(
                toolName = pending.toolName,
                args = pending.args,
                callId = pending.callId,
                confirmedByOwner = true,
            )
            repository.addMessage(
                role = "ASSISTANT",
                text = res.message,
                routingPath = "FAST",
                modelName = "owner-confirmed-tool",
                latencyMs = 1L,
                cardType = res.card?.cardType ?: "NONE",
                cardTitle = res.card?.cardTitle.orEmpty(),
                cardSubtitle = res.card?.cardSubtitle.orEmpty(),
                cardItems = res.card?.cardItems.orEmpty(),
            )
            repository.logAudit(
                trigger = "OWNER_CONFIRMED_TOOL",
                objective = pending.title,
                permissionDecision = PermissionDecision.ALLOWED.name,
                operation = pending.toolName.uppercase(Locale.ROOT),
                target = pending.category,
                result = if (res.verified) "Verified" else res.status,
                verificationEvidence = res.message,
            )
            _transient.value = _transient.value.copy(
                aiBusy = false,
                coreState = if (res.verified) OpticalCoreState.VERIFIED else OpticalCoreState.WARNING,
                statusBanner = res.message,
            )
            soundEngine.play(if (res.status == "error") SoundCue.ERROR_TONE else SoundCue.VERIFIED_OK, profile.soundEnabled, presence)
            voiceEngine.speak(res.message, profile.voiceEnabled, presence, lang, currentPronunciations())
        }
    }

    fun declinePendingToolConfirmation() {
        val pending = _transient.value.pendingToolConfirmation ?: return
        _transient.value = _transient.value.copy(pendingToolConfirmation = null)
        viewModelScope.launch {
            val msg = "Cancelled ${pending.title.lowercase(Locale.ROOT)} — no changes were made."
            repository.addMessage("ASSISTANT", msg, "FAST", "owner-declined", 1L)
            repository.logAudit(
                trigger = "OWNER_DECLINED_TOOL",
                objective = pending.title,
                permissionDecision = PermissionDecision.BLOCKED_BY_MODE.name,
                operation = pending.toolName.uppercase(Locale.ROOT),
                target = pending.category,
                result = "Cancelled by owner",
            )
            _transient.value = _transient.value.copy(statusBanner = msg)
        }
    }

    fun consumeCalendarPermissionRequest() {
        _transient.value = _transient.value.copy(requestCalendarPermission = false)
    }

    fun onCalendarPermissionResult(granted: Boolean) {
        _transient.value = _transient.value.copy(
            statusBanner = if (granted) {
                "Calendar permission granted. Ask again to read your upcoming events."
            } else {
                "Calendar permission denied — Ira cannot read calendar events."
            },
        )
    }

    fun consumeNotificationAccessRequest() {
        _transient.value = _transient.value.copy(requestNotificationAccess = false)
    }

    private fun buildOwnerContextSnapshot(profile: OwnerProfile): String {
        val tasks = currentTasks().take(6).joinToString("; ") { "${it.title} [${it.status}/${it.priority}]" }
        val videos = currentVideos().take(5).joinToString("; ") { "${it.title} (${it.stage})" }
        val sponsors = currentSponsors().take(5).joinToString("; ") { "${it.brand}: ${it.deliverable} [${it.paymentStatus}]" }
        val memories = currentMemories().filter { it.confirmationStatus != "SUPERSEDED" }.take(6)
            .joinToString("; ") { "${it.title} (${it.confirmationStatus}): ${it.content.take(80)}" }
        return """
            Timezone: ${profile.timezone}, Work start: ${profile.workStart}, Personal time: ${profile.personalTime}, Upload cadence: every ${profile.uploadCadenceDays} days
            Modes: Autonomy=${profile.autonomyMode}, Discipline=${profile.disciplineMode}, Presence=${profile.presenceMode}
            Tasks: ${tasks.ifBlank { "None logged yet" }}
            Videos: ${videos.ifBlank { "None logged yet" }}
            Sponsors: ${sponsors.ifBlank { "None logged yet" }}
            Memory: ${memories.ifBlank { "None logged yet" }}
        """.trimIndent()
    }

    fun generateDailySchedule() {
        val profile = currentProfile()
        val presence = safeEnum(profile.presenceMode, PresenceMode.NORMAL)
        val lang = safeEnum(profile.language, VoiceLanguage.HINGLISH)
        if (_transient.value.aiBusy) return

        viewModelScope.launch {
            val corrId = ItachiRepository.newCorrelationId()
            _transient.value = _transient.value.copy(
                aiBusy = true,
                errorBanner = null,
                coreState = OpticalCoreState.DEEP_REASONING,
            )
            soundEngine.play(SoundCue.DEEP_PULSE, profile.soundEnabled, presence)
            repository.addMessage("USER", "Generate a realistic plan for today protecting my personal time.", "DEEP")
            try {
                val reply = cortex.generateDailyPlan(
                    contextSummary = buildOwnerContextSnapshot(profile),
                    workStart = profile.workStart,
                    personalTime = profile.personalTime,
                    languagePreference = lang.label,
                )
                repository.addMessage(
                    role = "ASSISTANT",
                    text = reply.replyText,
                    routingPath = if (reply.isDeepPath) "DEEP" else "FAST",
                    modelName = reply.modelUsed,
                    latencyMs = reply.latencyMs,
                    cardType = reply.cardType,
                    cardTitle = reply.cardTitle,
                    cardSubtitle = reply.cardSubtitle,
                    cardItems = reply.cardItems,
                )
                repository.incrementTelemetry(reply.isDeepPath)
                val fallbackNote = reply.fallbackReason
                repository.recordTelemetry(
                    stage = if (reply.isDeepPath) "DEEP" else "FAST",
                    modelName = reply.modelUsed,
                    latencyMs = reply.latencyMs,
                    outcome = if (fallbackNote != null) "FALLBACK" else "OK",
                )
                repository.logAudit(
                    trigger = "DAILY_PLAN",
                    objective = "Build realistic schedule protecting personal window",
                    permissionDecision = PermissionDecision.ALLOWED.name,
                    operation = "GEMINI_PLANNER",
                    target = reply.modelUsed,
                    result = if (fallbackNote != null) "Fallback in ${reply.latencyMs}ms" else "Completed in ${reply.latencyMs}ms",
                    verificationEvidence = fallbackNote ?: "Protected window: ${profile.personalTime}",
                    correlationId = corrId,
                )
                _transient.value = _transient.value.copy(
                    aiBusy = false,
                    coreState = if (fallbackNote != null) OpticalCoreState.WARNING else OpticalCoreState.VERIFIED,
                    lastLatencyMs = reply.latencyMs,
                    lastModelUsed = reply.modelUsed,
                    lastSuggestedTask = reply.suggestedTaskTitle,
                    aiStatusText = if (fallbackNote != null) {
                        "Fallback · ${reply.modelUsed} (${reply.latencyMs}ms)"
                    } else {
                        "Online · ${reply.modelUsed} (${reply.latencyMs}ms)"
                    },
                    aiError = fallbackNote,
                    statusBanner = if (fallbackNote != null) "Answered by fallback (${reply.modelUsed}): $fallbackNote" else null,
                )
                soundEngine.play(SoundCue.VERIFIED_OK, profile.soundEnabled, presence)
                voiceEngine.speak(reply.replyText, profile.voiceEnabled, presence, lang, currentPronunciations())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Daily plan failed", e)
                _transient.value = _transient.value.copy(
                    aiBusy = false,
                    coreState = OpticalCoreState.WARNING,
                    errorBanner = e.localizedMessage ?: "Daily planner failed.",
                )
                soundEngine.play(SoundCue.ERROR_TONE, profile.soundEnabled, presence)
            }
        }
    }

    fun analyzeSelectedImage(uri: Uri, question: String, context: Context) {
        val profile = currentProfile()
        val presence = safeEnum(profile.presenceMode, PresenceMode.NORMAL)
        val lang = safeEnum(profile.language, VoiceLanguage.HINGLISH)
        if (_transient.value.aiBusy) return
        val promptLabel = question.trim().ifBlank { "Analyze this attached image for creator workflow insights." }

        viewModelScope.launch {
            val corrId = ItachiRepository.newCorrelationId()
            _transient.value = _transient.value.copy(
                aiBusy = true,
                errorBanner = null,
                coreState = OpticalCoreState.DEEP_REASONING,
            )
            soundEngine.play(SoundCue.DEEP_PULSE, profile.soundEnabled, presence)
            repository.addMessage("USER", "[Image attached] $promptLabel", "DEEP")
            try {
                val bitmap = withContext(Dispatchers.IO) { decodeScaledBitmap(context.applicationContext, uri, 1024) }
                    ?: throw IllegalArgumentException("Could not read selected image.")
                val reply = cortex.analyzeImage(
                    bitmap = bitmap,
                    question = promptLabel,
                    contextSummary = buildOwnerContextSnapshot(profile),
                    languagePreference = lang.label,
                )
                repository.addMessage(
                    role = "ASSISTANT",
                    text = reply.replyText,
                    routingPath = if (reply.isDeepPath) "DEEP" else "FAST",
                    modelName = reply.modelUsed,
                    latencyMs = reply.latencyMs,
                    cardType = reply.cardType,
                    cardTitle = reply.cardTitle,
                    cardSubtitle = reply.cardSubtitle,
                    cardItems = reply.cardItems,
                )
                repository.incrementTelemetry(reply.isDeepPath)
                val fallbackNote = reply.fallbackReason
                repository.recordTelemetry(
                    stage = "VISION",
                    modelName = reply.modelUsed,
                    latencyMs = reply.latencyMs,
                    outcome = if (fallbackNote != null) "FALLBACK" else "OK",
                )
                repository.logAudit(
                    trigger = "VISION_ANALYSIS",
                    objective = promptLabel.take(140),
                    permissionDecision = PermissionDecision.ALLOWED.name,
                    operation = "GEMINI_VISION",
                    target = reply.modelUsed,
                    result = if (fallbackNote != null) "Fallback in ${reply.latencyMs}ms" else "Completed in ${reply.latencyMs}ms",
                    verificationEvidence = fallbackNote ?: "Zero-permission Photo Picker input",
                    correlationId = corrId,
                )
                _transient.value = _transient.value.copy(
                    aiBusy = false,
                    coreState = if (fallbackNote != null) OpticalCoreState.WARNING else OpticalCoreState.VERIFIED,
                    lastLatencyMs = reply.latencyMs,
                    lastModelUsed = reply.modelUsed,
                    lastSuggestedTask = reply.suggestedTaskTitle,
                    aiStatusText = if (fallbackNote != null) {
                        "Fallback · ${reply.modelUsed} (${reply.latencyMs}ms)"
                    } else {
                        "Online · ${reply.modelUsed} (${reply.latencyMs}ms)"
                    },
                    aiError = fallbackNote,
                    statusBanner = if (fallbackNote != null) "Answered by fallback (${reply.modelUsed}): $fallbackNote" else null,
                )
                soundEngine.play(SoundCue.VERIFIED_OK, profile.soundEnabled, presence)
                voiceEngine.speak(reply.replyText, profile.voiceEnabled, presence, lang, currentPronunciations())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis failed", e)
                val msg = e.localizedMessage ?: "Image analysis failed. Check connectivity and retry."
                _transient.value = _transient.value.copy(
                    aiBusy = false,
                    coreState = OpticalCoreState.WARNING,
                    errorBanner = msg,
                )
                soundEngine.play(SoundCue.ERROR_TONE, profile.soundEnabled, presence)
                repository.logAudit(
                    trigger = "VISION_ANALYSIS",
                    objective = promptLabel.take(140),
                    permissionDecision = PermissionDecision.ALLOWED.name,
                    operation = "GEMINI_VISION",
                    result = "Failed: ${msg.take(160)}",
                    correlationId = corrId,
                )
            }
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val largest = max(w, h)
                if (largest > maxDim && largest > 0) {
                    val scale = maxDim.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (w * scale).roundToInt().coerceAtLeast(1),
                        (h * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            var sample = 1
            val largest = max(boundsOpts.outWidth, boundsOpts.outHeight)
            while (largest / sample > maxDim) sample *= 2
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        }
    }

    fun auditionVoice(language: VoiceLanguage, phrase: String) {
        val profile = currentProfile()
        val presence = safeEnum(profile.presenceMode, PresenceMode.NORMAL)
        if (presence.suppressSpeech) {
            _transient.value = _transient.value.copy(
                statusBanner = "Presence is ${presence.label} — speech output is muted.",
            )
            return
        }
        voiceEngine.speak(
            text = phrase,
            voiceEnabled = true,
            presenceMode = presence,
            language = language,
            dictionary = currentPronunciations(),
            onLatencyMeasured = { latencyMs, outcome ->
                viewModelScope.launch {
                    repository.recordTelemetry("VOICE", "android-tts-${language.localeTag}", latencyMs, outcome)
                }
            },
        )
        _transient.value = _transient.value.copy(
            statusBanner = "Playing ${language.label} audition with ${currentPronunciations().size} dictionary rule(s).",
        )
    }

    fun setMode(mode: InterfaceMode) {
        if (mode == InterfaceMode.CONTROL_CENTER) {
            _transient.value = _transient.value.copy(activeMode = mode, requestedNavIndex = 3)
        } else {
            _transient.value = _transient.value.copy(activeMode = mode)
        }
    }

    fun triggerEmergencyStop(reason: String, context: Context) {
        GuardianBus.triggerEmergencyStop(reason)
        liveVoiceEngine.stopSession()
        voiceEngine.stopSpeaking()
        voiceEngine.stopListening()
        FloatingBubbleService.stop(context)
        BriefingScheduler.cancelAllRoutines(context)
        _transient.value = _transient.value.copy(
            aiBusy = false,
            coreState = OpticalCoreState.WARNING,
            statusBanner = "GUARDIAN Emergency Stop active: $reason",
        )
        viewModelScope.launch {
            repository.logAudit(
                trigger = "EMERGENCY_STOP",
                objective = "Immediate halt of active speech, bubble overlay, and scheduled work",
                permissionDecision = PermissionDecision.BLOCKED_BY_MODE.name,
                operation = "GUARDIAN_STOP",
                target = "all_surfaces",
                result = "Halted safely",
                verificationEvidence = reason,
            )
        }
    }

    fun resumeFromEmergencyStop(context: Context) {
        GuardianBus.clearHalt()
        val p = currentProfile()
        val presence = safeEnum(p.presenceMode, PresenceMode.NORMAL)
        BriefingScheduler.saveRoutineTimes(context, p.workPrepTime, p.workStart, p.focusReviewTime, p.personalTime, presence.suppressSpeech)
        BriefingScheduler.scheduleDailyRoutines(context)
        _transient.value = _transient.value.copy(
            coreState = OpticalCoreState.IDLE,
            statusBanner = "Guardian cleared. Operations resumed.",
        )
    }

    fun scheduleBriefingsNow(context: Context) {
        val p = currentProfile()
        val presence = safeEnum(p.presenceMode, PresenceMode.NORMAL)
        BriefingScheduler.saveRoutineTimes(context, p.workPrepTime, p.workStart, p.focusReviewTime, p.personalTime, presence.suppressSpeech)
        BriefingScheduler.scheduleDailyRoutines(context)
        BriefingScheduler.enqueueOfflineSync(context)
        _transient.value = _transient.value.copy(
            statusBanner = if (presence.suppressSpeech) {
                "Briefings paused while Presence is ${presence.label}."
            } else {
                "Scheduled WorkManager alerts (${p.workPrepTime}, ${p.workStart}, ${p.focusReviewTime})."
            }
        )
    }

    fun testBriefingNow(context: Context) {
        BriefingScheduler.triggerImmediateTestBrief(context)
        _transient.value = _transient.value.copy(statusBanner = "Test briefing queued via WorkManager.")
    }

    fun launchControlAction(action: ControlActionId, context: Context, payload: String = "") {
        val start = System.currentTimeMillis()
        val res = ControlActionEngine.executeIntentAction(context, action, payload)
        val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        viewModelScope.launch {
            repository.recordTelemetry("CONTROL", action.name, elapsed, if (res.succeeded) "OK" else "ERROR")
            repository.logAudit(
                trigger = "CONTROL_INTENT",
                objective = action.label,
                permissionDecision = if (GuardianBus.emergencyHalted.value) PermissionDecision.BLOCKED_BY_MODE.name else PermissionDecision.ALLOWED.name,
                operation = action.name,
                target = res.target,
                result = if (res.succeeded) "Launched" else "Failed",
                verificationEvidence = res.evidence,
            )
        }
        _transient.value = _transient.value.copy(
            statusBanner = if (res.succeeded) "Opened ${action.label}" else res.evidence,
        )
    }

    fun runWorkflow(wf: WorkflowRecord) {
        viewModelScope.launch {
            _transient.value = _transient.value.copy(
                activeMode = InterfaceMode.EXECUTION,
                requestedNavIndex = 0,
                coreState = OpticalCoreState.EXECUTING,
            )
            val result = ControlActionEngine.runWorkflowSteps(
                steps = wf.steps,
                verificationLabel = wf.verification,
                onProgress = { progress ->
                    _transient.value = _transient.value.copy(activeWorkflowSteps = progress)
                },
            )
            repository.logAudit(
                trigger = "WORKFLOW_SIMULATION",
                objective = wf.name,
                permissionDecision = if (result.succeeded) PermissionDecision.ALLOWED.name else PermissionDecision.BLOCKED_BY_MODE.name,
                operation = "SIMULATE_WORKFLOW_V${wf.version}",
                target = wf.id,
                result = if (result.succeeded) "Simulated" else "Halted",
                verificationEvidence = result.evidence,
            )
            _transient.value = _transient.value.copy(
                coreState = if (result.succeeded) OpticalCoreState.IDLE else OpticalCoreState.WARNING,
                statusBanner = result.evidence,
            )
        }
    }

    fun enqueueOfflineTask(payload: String, context: Context) {
        if (payload.isBlank()) return
        viewModelScope.launch {
            val res = repository.enqueueOfflineAction("TASK_NOTE", payload)
            if (res.isSuccess) {
                BriefingScheduler.enqueueOfflineSync(context)
                _transient.value = _transient.value.copy(statusBanner = "Queued offline action with idempotency key.")
            } else {
                _transient.value = _transient.value.copy(errorBanner = res.exceptionOrNull()?.localizedMessage)
            }
        }
    }

    fun replayOfflineItem(item: OfflineActionItem) {
        viewModelScope.launch {
            val created = repository.addTask(
                title = item.payload.take(120),
                objective = "Replayed from offline queue (${item.idempotencyKey})",
                priority = "MEDIUM",
                routingPath = "FAST",
                trigger = "OFFLINE_REPLAY",
            )
            if (created.isSuccess) {
                repository.updateOfflineAction(item.id, "SYNCED", item.retryCount + 1L, "")
                _transient.value = _transient.value.copy(statusBanner = "Replayed & synced to Tasks.")
            } else {
                repository.updateOfflineAction(
                    item.id,
                    "FAILED",
                    item.retryCount + 1L,
                    created.exceptionOrNull()?.localizedMessage ?: "Retry failed",
                )
            }
        }
    }

    fun deleteOfflineItem(itemId: String) {
        viewModelScope.launch { repository.deleteOfflineAction(itemId) }
    }

    fun syncWorkspaceWithToken(accessToken: String) {
        viewModelScope.launch {
            _transient.value = _transient.value.copy(workspaceSyncBusy = true, errorBanner = null)
            val start = System.currentTimeMillis()
            try {
                val results = listOf(
                    NexusWorkspaceClient.fetchGmailSponsorThreads(accessToken),
                    NexusWorkspaceClient.fetchCalendarUpcoming(accessToken),
                    NexusWorkspaceClient.fetchDriveRecentAssets(accessToken),
                    NexusWorkspaceClient.fetchYouTubeChannelSummary(accessToken),
                )
                results.forEach { res ->
                    val status = if (res.succeeded) "CONNECTED" else res.errorKind.name
                    repository.upsertConnectorState(
                        connectorId = res.connectorId,
                        authStatus = status,
                        lastSummary = if (res.succeeded) res.summary else "${res.summary} ${res.recoveryHint}".trim(),
                        errorKind = res.errorKind.name,
                        items = res.items,
                    )
                }
                val okCount = results.count { it.succeeded }
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                repository.recordTelemetry("NEXUS", "google-workspace-rest", elapsed, if (okCount == results.size) "OK" else "ERROR")
                repository.logAudit(
                    trigger = "NEXUS_SYNC",
                    objective = "Sync Gmail, Calendar, Drive & YouTube via OAuth",
                    permissionDecision = PermissionDecision.ALLOWED.name,
                    operation = "WORKSPACE_SYNC",
                    target = "google-workspace",
                    result = "$okCount/${results.size} connectors succeeded",
                    verificationEvidence = "Latency ${elapsed}ms",
                )
                _transient.value = _transient.value.copy(
                    workspaceSyncBusy = false,
                    statusBanner = "Synced $okCount/${results.size} Google Workspace connectors.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _transient.value = _transient.value.copy(
                    workspaceSyncBusy = false,
                    errorBanner = e.localizedMessage ?: "Workspace sync failed",
                )
            }
        }
    }

    fun recordWorkspaceConnectorError(message: String) {
        _transient.value = _transient.value.copy(
            workspaceSyncBusy = false,
            errorBanner = message,
        )
    }

    // Voice controls (Gemini Live primary + Android SpeechRecognizer/TTS fallback)
    fun toggleVoiceListening() {
        if (liveVoiceStatus.value.isActive) {
            liveVoiceEngine.stopSession()
            _transient.value = _transient.value.copy(coreState = OpticalCoreState.IDLE)
            return
        }
        if (voiceStatus.value.listening) {
            voiceEngine.stopListening()
            _transient.value = _transient.value.copy(coreState = OpticalCoreState.IDLE)
            return
        }
        val profile = currentProfile()
        val lang = safeEnum(profile.language, VoiceLanguage.HINGLISH)
        voiceEngine.stopSpeaking()

        if (liveVoiceStatus.value.liveEnabled) {
            _transient.value = _transient.value.copy(coreState = OpticalCoreState.LISTENING, errorBanner = null)
            liveVoiceEngine.startSession(
                language = lang,
                declarations = IraToolDeclarations.allDeclarations + mcpManager.asFunctionDeclarations(),
                executeTool = { call ->
                    toolExecutor.execute(
                        toolName = call.name,
                        args = call.args,
                        callId = call.id,
                    )
                },
                onToolResultUi = { res ->
                    if (res.pendingConfirmation != null) {
                        _transient.value = _transient.value.copy(
                            pendingToolConfirmation = res.pendingConfirmation,
                            coreState = OpticalCoreState.WARNING,
                        )
                    }
                    if (res.status == "needs_permission") {
                        when (res.toolName) {
                            "calendar_read" -> _transient.value = _transient.value.copy(requestCalendarPermission = true)
                            "read_notifications" -> _transient.value = _transient.value.copy(requestNotificationAccess = true)
                        }
                    }
                    if (res.card != null) {
                        viewModelScope.launch {
                            repository.addMessage(
                                role = "ASSISTANT",
                                text = res.message,
                                routingPath = "LIVE",
                                modelName = "gemini-4-live",
                                latencyMs = 1L,
                                cardType = res.card.cardType,
                                cardTitle = res.card.cardTitle,
                                cardSubtitle = res.card.cardSubtitle,
                                cardItems = res.card.cardItems,
                            )
                        }
                    }
                },
                onTranscriptTurn = { userText, assistantText ->
                    viewModelScope.launch {
                        repository.addMessage("USER", userText, "LIVE", "gemini-4-live", 1L)
                        repository.addMessage("ASSISTANT", assistantText, "LIVE", "gemini-4-live", 1L)
                    }
                },
                onFallbackToTts = { reason ->
                    _transient.value = _transient.value.copy(
                        statusBanner = "Gemini Live unavailable — switched to Android voice ($reason)",
                    )
                    startAndroidVoiceFallback(lang)
                },
            )
            return
        }

        startAndroidVoiceFallback(lang)
    }

    private fun startAndroidVoiceFallback(lang: VoiceLanguage) {
        _transient.value = _transient.value.copy(coreState = OpticalCoreState.LISTENING, errorBanner = null)
        voiceEngine.startListening(
            language = lang,
            onResult = { transcript -> submitCommand(transcript) },
            onError = { err ->
                _transient.value = _transient.value.copy(
                    coreState = OpticalCoreState.WARNING,
                    statusBanner = err,
                )
            },
        )
    }

    fun toggleLiveVoiceEnabled(enabled: Boolean) {
        liveVoiceEngine.setLiveEnabled(enabled)
    }

    fun selectLiveVoice(voiceName: String) {
        liveVoiceEngine.selectVoice(voiceName)
    }

    fun previewLiveVoice(voiceName: String) {
        val profile = currentProfile()
        val lang = safeEnum(profile.language, VoiceLanguage.HINGLISH)
        val presence = safeEnum(profile.presenceMode, PresenceMode.NORMAL)
        liveVoiceEngine.previewVoice(
            voiceName = voiceName,
            language = lang,
            fallbackSpeak = { phrase, _ ->
                voiceEngine.speak(
                    text = phrase,
                    voiceEnabled = true,
                    presenceMode = if (presence.suppressSpeech) PresenceMode.NORMAL else presence,
                    language = lang,
                    dictionary = currentPronunciations(),
                )
            },
        )
    }

    // MCP server management (no-login Streamable HTTP servers)
    fun addMcpServer(name: String, url: String) {
        viewModelScope.launch {
            val res = mcpManager.addAndConnectServer(name, url)
            res.fold(
                onSuccess = { state ->
                    _transient.value = _transient.value.copy(
                        statusBanner = "Connected ${state.config.name} (${state.tools.size} tools).",
                    )
                },
                onFailure = { err ->
                    _transient.value = _transient.value.copy(
                        errorBanner = "MCP error: ${err.localizedMessage ?: "Failed to connect"}",
                    )
                },
            )
        }
    }

    fun refreshMcpServer(serverId: String) {
        viewModelScope.launch {
            val res = mcpManager.connectServer(serverId)
            res.fold(
                onSuccess = { state ->
                    _transient.value = _transient.value.copy(
                        statusBanner = "Refreshed ${state.config.name} (${state.tools.size} tools).",
                    )
                },
                onFailure = { err ->
                    _transient.value = _transient.value.copy(
                        errorBanner = "MCP refresh failed: ${err.localizedMessage ?: "unreachable"}",
                    )
                },
            )
        }
    }

    fun toggleMcpServer(serverId: String, enabled: Boolean) {
        viewModelScope.launch {
            mcpManager.toggleServer(serverId, enabled)
        }
    }

    fun removeMcpServer(serverId: String) {
        mcpManager.removeServer(serverId)
        _transient.value = _transient.value.copy(statusBanner = "MCP server removed.")
    }

    fun stopAudioOutput() {
        liveVoiceEngine.stopSession()
        voiceEngine.stopSpeaking()
        voiceEngine.stopListening()
        _transient.value = _transient.value.copy(coreState = OpticalCoreState.IDLE)
    }

    // Tasks
    fun addTask(title: String, objective: String, priority: String, deadline: String, requiresApproval: Boolean) {
        viewModelScope.launch {
            val res = repository.addTask(title, objective, priority, "FAST", "USER", deadline, requiresApproval)
            if (res.isSuccess) {
                repository.logAudit(
                    "UI_ACTION", "Add task", if (requiresApproval) "APPROVAL_REQUIRED" else "ALLOWED",
                    "ADD_TASK", title, "Task created",
                )
                _transient.value = _transient.value.copy(statusBanner = "Task saved", lastSuggestedTask = "")
            } else {
                _transient.value = _transient.value.copy(errorBanner = res.exceptionOrNull()?.localizedMessage)
            }
        }
    }

    fun transitionTask(task: ItachiTask, newStatus: String, evidence: String = "") {
        viewModelScope.launch {
            val updates = mutableMapOf<String, Any>("status" to newStatus)
            if (evidence.isNotBlank()) updates["evidence"] = evidence
            if (newStatus == "RUNNING" && task.requiresApproval) updates["approvalGranted"] = true
            val res = repository.updateTask(task.id, updates)
            if (res.isSuccess) {
                repository.logAudit(
                    "TASK_TRANSITION", task.title,
                    if (newStatus == "RUNNING" && task.requiresApproval) "ALLOWED" else "ALLOWED",
                    "SET_STATUS_$newStatus", task.id, "Transitioned to $newStatus", evidence, task.correlationId,
                )
            }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch { repository.deleteTask(taskId) }
    }

    // Memory
    fun addMemory(category: String, title: String, content: String, confirmation: String, linkedEntity: String) {
        viewModelScope.launch {
            val res = repository.addMemory(category, title, content, "Owner input", 1.0, confirmation, linkedEntity)
            if (res.isSuccess) {
                _transient.value = _transient.value.copy(statusBanner = "Memory record stored")
            } else {
                _transient.value = _transient.value.copy(errorBanner = res.exceptionOrNull()?.localizedMessage)
            }
        }
    }

    fun correctMemory(old: MemoryRecord, newTitle: String, newContent: String) {
        viewModelScope.launch {
            val res = repository.supersedeMemory(old.id, old.category, newTitle, newContent, old.linkedEntity)
            if (res.isSuccess) {
                repository.logAudit(
                    "MEMORY_CORRECTION", old.title, "ALLOWED", "SUPERSEDE_MEMORY",
                    old.id, "Corrected by owner", "Old record retained as SUPERSEDED",
                )
                _transient.value = _transient.value.copy(statusBanner = "Correction supersedes previous record")
            }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch { repository.deleteMemory(memoryId) }
    }

    fun importDecisionsFromText(rawText: String) {
        if (rawText.isBlank()) return
        viewModelScope.launch {
            _transient.value = _transient.value.copy(memoryImportBusy = true, coreState = OpticalCoreState.DEEP_REASONING)
            try {
                val (items, model) = cortex.extractMemoriesFromExport(rawText)
                items.forEach { item ->
                    repository.addMemory(
                        category = item.category,
                        title = item.title,
                        content = item.content,
                        source = "Manual import ($model)",
                        confidence = if (item.confirmationStatus == "CONFIRMED") 0.92 else 0.72,
                        confirmationStatus = item.confirmationStatus,
                    )
                }
                repository.incrementTelemetry(true)
                repository.logAudit("MANUAL_IMPORT", "Extract assistant decisions", "ALLOWED", "IMPORT_MEMORY", model, "Imported ${items.size} items")
                _transient.value = _transient.value.copy(
                    memoryImportBusy = false,
                    coreState = OpticalCoreState.VERIFIED,
                    statusBanner = "Imported ${items.size} memory record(s)",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _transient.value = _transient.value.copy(
                    memoryImportBusy = false,
                    coreState = OpticalCoreState.WARNING,
                    errorBanner = e.localizedMessage ?: "Import extraction failed",
                )
            }
        }
    }

    // Creator Studio: Videos
    fun addVideo(title: String, stage: String, sponsor: String, targetDate: String, estHours: Double) {
        viewModelScope.launch {
            val res = repository.addVideo(title, stage, sponsor, targetDate, estHours)
            if (res.isSuccess) _transient.value = _transient.value.copy(statusBanner = "Video added to pipeline")
        }
    }

    fun advanceVideoStage(video: CreatorVideo, stage: String) {
        viewModelScope.launch { repository.updateVideo(video.id, mapOf("stage" to stage)) }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch { repository.deleteVideo(videoId) }
    }

    fun researchVideoConcepts(topicHint: String) {
        viewModelScope.launch {
            _transient.value = _transient.value.copy(conceptsBusy = true, coreState = OpticalCoreState.DEEP_REASONING, errorBanner = null)
            try {
                val (concepts, model) = cortex.generateVideoConcepts(
                    topicHint = topicHint,
                    cadenceDays = currentProfile().uploadCadenceDays,
                    existingTitles = currentVideos().map { it.title },
                )
                repository.incrementTelemetry(true)
                repository.logAudit("RESEARCH", "Generate video concepts", "ALLOWED", "RESEARCH_CONCEPTS", model, "Returned ${concepts.size} concepts")
                _transient.value = _transient.value.copy(
                    conceptsBusy = false,
                    generatedConcepts = concepts,
                    coreState = OpticalCoreState.VERIFIED,
                    statusBanner = "Generated ${concepts.size} concept(s) via $model",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _transient.value = _transient.value.copy(
                    conceptsBusy = false,
                    coreState = OpticalCoreState.WARNING,
                    errorBanner = e.localizedMessage ?: "Research failed",
                )
            }
        }
    }

    // Creator Studio: Sponsors
    fun addSponsor(brand: String, deliverable: String, deadline: String, amountInr: Long, paymentStatus: String) {
        viewModelScope.launch {
            repository.addSponsor(brand, deliverable, deadline, amountInr, "NOT_SENT", paymentStatus, "PENDING_REVIEW")
            _transient.value = _transient.value.copy(statusBanner = "Sponsor deal saved")
        }
    }

    fun updateSponsorStatus(deal: SponsorDeal, invoiceStatus: String, paymentStatus: String) {
        viewModelScope.launch {
            repository.updateSponsor(deal.id, mapOf("invoiceStatus" to invoiceStatus, "paymentStatus" to paymentStatus))
        }
    }

    fun analyzeSponsorThread(rawEmail: String) {
        if (rawEmail.isBlank()) return
        viewModelScope.launch {
            _transient.value = _transient.value.copy(sponsorAnalysisBusy = true, coreState = OpticalCoreState.DEEP_REASONING, errorBanner = null)
            try {
                val (analysis, model) = cortex.analyzeSponsorThread(rawEmail)
                repository.addSponsor(
                    brand = analysis.brand,
                    deliverable = analysis.deliverable,
                    deadline = analysis.deadline,
                    amountInr = analysis.amountInrEstimate,
                    invoiceStatus = "NOT_SENT",
                    paymentStatus = "EXPECTED",
                    confirmationStatus = analysis.confirmationState,
                    contactNote = analysis.risks,
                    draftReply = analysis.draftReply,
                )
                repository.incrementTelemetry(true)
                repository.logAudit(
                    "SPONSOR_ANALYSIS", "Analyze thread & draft reply (never auto-sent)",
                    PermissionDecision.APPROVAL_REQUIRED.name, "DRAFT_REPLY", analysis.brand,
                    "Draft saved for owner review", "Model: $model",
                )
                _transient.value = _transient.value.copy(
                    sponsorAnalysisBusy = false,
                    coreState = OpticalCoreState.VERIFIED,
                    statusBanner = "Analyzed ${analysis.brand}. Draft reply saved — NOT sent.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _transient.value = _transient.value.copy(
                    sponsorAnalysisBusy = false,
                    coreState = OpticalCoreState.WARNING,
                    errorBanner = e.localizedMessage ?: "Sponsor analysis failed",
                )
            }
        }
    }

    fun deleteSponsor(sponsorId: String) {
        viewModelScope.launch { repository.deleteSponsor(sponsorId) }
    }

    // Pronunciations & Workflows
    fun addPronunciation(term: String, spokenAs: String, category: String) {
        viewModelScope.launch { repository.addPronunciation(term, spokenAs, category) }
    }

    fun deletePronunciation(entryId: String) {
        viewModelScope.launch { repository.deletePronunciation(entryId) }
    }

    fun addWorkflow(name: String, objective: String, preconditions: String, stepsCsv: String, verification: String) {
        val steps = stepsCsv.split("\n", ";").map { it.trim() }.filter { it.isNotBlank() }
        viewModelScope.launch {
            repository.addWorkflow(name, objective, preconditions, steps, verification)
            _transient.value = _transient.value.copy(statusBanner = "Workflow saved (v1)")
        }
    }

    fun deleteWorkflow(id: String) {
        viewModelScope.launch { repository.deleteWorkflow(id) }
    }

    // Discipline simulator (AT-10)
    fun simulateDiscipline(
        activity: String,
        researchRelated: Boolean,
        personalBreak: Boolean,
        unsavedWorkRisk: Boolean,
    ) {
        val p = currentProfile()
        val urgentCount = currentTasks().count { it.priority == "URGENT" && it.status !in listOf("SUCCEEDED", "CANCELLED") }
            .coerceAtLeast(1)
        val result = DisciplineEvaluator.evaluate(
            mode = safeEnum(p.disciplineMode, DisciplineMode.CONTEXTUAL),
            presenceMode = safeEnum(p.presenceMode, PresenceMode.NORMAL),
            activityContext = activity,
            isResearchRelated = researchRelated,
            isPersonalBreak = personalBreak,
            urgentTaskCount = urgentCount,
            unsavedWorkRisk = unsavedWorkRisk,
        )
        _transient.value = _transient.value.copy(disciplineSimulation = result)
    }

    fun clearConversation() {
        viewModelScope.launch {
            repository.clearMessages()
            _transient.value = _transient.value.copy(statusBanner = "Conversation cleared")
        }
    }

    fun generateExportPreview() {
        val json = repository.exportAllAsJson(
            profile = (profileState.value as? DataState.Ready)?.data,
            tasks = currentTasks(),
            memories = currentMemories(),
            videos = currentVideos(),
            sponsors = currentSponsors(),
            workflows = currentWorkflows(),
            pronunciations = currentPronunciations(),
        )
        _transient.value = _transient.value.copy(exportedJsonPreview = json)
    }

    fun dismissExportPreview() {
        _transient.value = _transient.value.copy(exportedJsonPreview = null)
    }

    fun deleteAllData() {
        viewModelScope.launch {
            val res = repository.deleteAllUserData()
            if (res.isSuccess) {
                _transient.value = _transient.value.copy(statusBanner = "All cloud data erased")
            } else {
                _transient.value = _transient.value.copy(errorBanner = res.exceptionOrNull()?.localizedMessage)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        liveVoiceEngine.release()
        voiceEngine.release()
    }
}
