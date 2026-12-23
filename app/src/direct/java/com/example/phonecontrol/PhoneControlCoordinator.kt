package com.example.phonecontrol

import android.content.Context
import com.example.core.GuardianBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates the direct-flavor phone control loop:
 * read screen -> Gemini picks 1 fixed action -> safety & sensitive-screen checks ->
 * confirm if send/delete/buy -> execute -> verify -> repeat (max 15 steps).
 */
object PhoneControlCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val planner = PhoneControlAiPlanner()

    private val _state = MutableStateFlow(PhoneControlUiState())
    val state: StateFlow<PhoneControlUiState> = _state.asStateFlow()

    private var runJob: Job? = null
    private var confirmationDeferred: CompletableDeferred<Boolean>? = null

    init {
        scope.launch {
            ItachiAccessibilityService.isConnected.collect { connected ->
                _state.update { it.copy(serviceConnected = connected) }
            }
        }
        scope.launch {
            GuardianBus.stopEpoch.collect {
                if (runJob?.isActive == true) {
                    stop(GuardianBus.lastStopReason.value.ifBlank { "Stopped by Guardian Emergency Stop." })
                }
            }
        }
    }

    fun refreshConsent(context: Context) {
        val accepted = PhoneControlConsentPrefs.isConsentAccepted(context)
        val ts = PhoneControlConsentPrefs.getConsentTimestampMs(context)
        _state.update {
            it.copy(
                consentAccepted = accepted,
                consentTimestampMs = ts,
                phase = if (!accepted && it.phase == PhoneControlPhase.IDLE) PhoneControlPhase.CONSENT_REQUIRED else it.phase,
            )
        }
    }

    fun acceptConsent(context: Context) {
        val ts = PhoneControlConsentPrefs.acceptConsent(context)
        _state.update {
            it.copy(
                consentAccepted = true,
                consentTimestampMs = ts,
                phase = PhoneControlPhase.IDLE,
                statusMessage = "Consent saved. Enable Accessibility to start phone control.",
                lastError = null,
            )
        }
    }

    fun revokeConsent(context: Context) {
        stop("Stopped: phone control consent revoked.")
        PhoneControlConsentPrefs.revokeConsent(context)
        _state.update {
            it.copy(
                consentAccepted = false,
                consentTimestampMs = 0L,
                phase = PhoneControlPhase.CONSENT_REQUIRED,
                statusMessage = "Consent revoked. Phone control is disabled.",
            )
        }
    }

    fun respondToConfirmation(approved: Boolean) {
        confirmationDeferred?.complete(approved)
    }

    fun stop(reason: String = "Stopped by user.") {
        confirmationDeferred?.complete(false)
        confirmationDeferred = null
        val job = runJob
        runJob = null
        job?.cancel()
        ItachiAccessibilityService.instance?.setAutomationOverlayVisible(false)
        _state.update {
            val nextPhase = if (it.phase == PhoneControlPhase.BLOCKED_SENSITIVE ||
                it.phase == PhoneControlPhase.COMPLETED ||
                it.phase == PhoneControlPhase.FAILED
            ) {
                it.phase
            } else {
                PhoneControlPhase.STOPPED
            }
            it.copy(
                phase = nextPhase,
                pendingConfirmation = null,
                statusMessage = reason,
            )
        }
    }

    fun start(context: Context, rawGoal: String) {
        val goal = rawGoal.trim()
        if (goal.isBlank()) {
            _state.update { it.copy(lastError = "Enter a goal first.") }
            return
        }
        if (!PhoneControlConsentPrefs.isConsentAccepted(context)) {
            _state.update {
                it.copy(
                    consentAccepted = false,
                    phase = PhoneControlPhase.CONSENT_REQUIRED,
                    lastError = "Please read and accept the consent screen first.",
                )
            }
            return
        }
        if (GuardianBus.emergencyHalted.value) {
            _state.update {
                it.copy(
                    phase = PhoneControlPhase.STOPPED,
                    lastError = "Guardian Emergency Stop is active. Resume it before starting.",
                )
            }
            return
        }
        val service = ItachiAccessibilityService.instance
        if (service == null) {
            _state.update {
                it.copy(
                    serviceConnected = false,
                    lastError = "Enable \"Itachi Direct Phone Control\" in Android Accessibility Settings first.",
                )
            }
            return
        }

        stop("Starting new run…")
        _state.update {
            it.copy(
                goal = goal,
                phase = PhoneControlPhase.RUNNING,
                stepNumber = 0,
                logs = emptyList(),
                pendingConfirmation = null,
                lastError = null,
                statusMessage = "Running step 1/${PhoneControlSafety.MAX_STEPS}…",
            )
        }

        runJob = scope.launch {
            try {
                runLoop(service, goal)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                service.setAutomationOverlayVisible(false)
                _state.update {
                    it.copy(
                        phase = PhoneControlPhase.FAILED,
                        pendingConfirmation = null,
                        lastError = e.localizedMessage ?: e::class.simpleName,
                        statusMessage = "Stopped due to unexpected error.",
                    )
                }
            } finally {
                service.setAutomationOverlayVisible(false)
            }
        }
    }

    private suspend fun runLoop(service: ItachiAccessibilityService, goal: String) {
        val history = mutableListOf<StepLogEntry>()

        for (step in 1..PhoneControlSafety.MAX_STEPS) {
            if (GuardianBus.emergencyHalted.value) {
                finish(PhoneControlPhase.STOPPED, "Stopped by Guardian Emergency Stop.")
                return
            }

            service.setAutomationOverlayVisible(true, "$step/${PhoneControlSafety.MAX_STEPS}", null)
            _state.update {
                it.copy(
                    phase = PhoneControlPhase.RUNNING,
                    stepNumber = step,
                    pendingConfirmation = null,
                    statusMessage = "Step $step/${PhoneControlSafety.MAX_STEPS}: Reading screen…",
                )
            }

            val before = service.captureSnapshot()
            _state.update { it.copy(activePackage = before.packageName) }

            val sensitiveBefore = PhoneControlSafety.checkSensitiveScreen(before)
            if (sensitiveBefore.blocked) {
                appendLog(
                    history,
                    StepLogEntry(
                        stepNumber = step,
                        actionLabel = "BLOCKED",
                        targetLabel = before.packageName.ifBlank { sensitiveBefore.category },
                        reason = sensitiveBefore.category,
                        executed = false,
                        verified = true,
                        detail = sensitiveBefore.reason,
                    ),
                )
                finish(PhoneControlPhase.BLOCKED_SENSITIVE, sensitiveBefore.reason)
                return
            }

            _state.update {
                it.copy(statusMessage = "Step $step/${PhoneControlSafety.MAX_STEPS}: Asking Gemini…")
            }

            val decisionResult = planner.chooseNextAction(
                goal = goal,
                stepNumber = step,
                maxSteps = PhoneControlSafety.MAX_STEPS,
                snapshot = before,
                recentHistory = history,
            )
            val decision = decisionResult.getOrElse { err ->
                val msg = err.localizedMessage ?: "Gemini planner failed."
                appendLog(
                    history,
                    StepLogEntry(
                        stepNumber = step,
                        actionLabel = "ERROR",
                        targetLabel = "Planner",
                        reason = "",
                        executed = false,
                        verified = false,
                        detail = msg,
                    ),
                )
                _state.update { it.copy(lastError = msg) }
                finish(PhoneControlPhase.FAILED, "Stopped: $msg")
                return
            }

            val targetNode = decision.nodeId?.let { id -> before.nodes.firstOrNull { it.id == id } }
            val targetLabel = when (decision.action) {
                PhoneActionType.TAP, PhoneActionType.TYPE -> targetNode?.displayLabel ?: "node #${decision.nodeId}"
                PhoneActionType.SCROLL -> decision.direction.name
                PhoneActionType.OPEN_APP -> decision.appName
                else -> before.packageName.ifBlank { "screen" }
            }

            if (decision.action == PhoneActionType.DONE) {
                appendLog(
                    history,
                    StepLogEntry(
                        stepNumber = step,
                        actionLabel = "DONE",
                        targetLabel = targetLabel,
                        reason = decision.reason,
                        executed = true,
                        verified = true,
                        detail = decision.reason.ifBlank { "Goal completed." },
                        modelUsed = decision.modelUsed,
                        latencyMs = decision.latencyMs,
                    ),
                )
                finish(PhoneControlPhase.COMPLETED, "Completed in $step step(s): ${decision.reason.ifBlank { "Done." }}")
                return
            }

            if (decision.action == PhoneActionType.STOP) {
                appendLog(
                    history,
                    StepLogEntry(
                        stepNumber = step,
                        actionLabel = "STOP",
                        targetLabel = targetLabel,
                        reason = decision.reason,
                        executed = false,
                        verified = true,
                        detail = decision.reason.ifBlank { "Planner stopped for safety." },
                        modelUsed = decision.modelUsed,
                        latencyMs = decision.latencyMs,
                    ),
                )
                finish(PhoneControlPhase.STOPPED, decision.reason.ifBlank { "Stopped by planner." })
                return
            }

            // Explicit human confirmation before sending, deleting, or buying.
            val confirmReq = PhoneControlSafety.evaluateConfirmationRequirement(decision, before)
            if (confirmReq.required) {
                val pending = PendingConfirmation(
                    stepNumber = step,
                    decision = decision,
                    targetLabel = targetLabel,
                    category = confirmReq.category,
                    reason = confirmReq.reason,
                )
                val deferred = CompletableDeferred<Boolean>()
                confirmationDeferred = deferred
                service.setAutomationOverlayVisible(true, "$step/${PhoneControlSafety.MAX_STEPS}", pending)
                _state.update {
                    it.copy(
                        phase = PhoneControlPhase.AWAITING_CONFIRMATION,
                        pendingConfirmation = pending,
                        statusMessage = "Approval needed before ${confirmReq.category}: $targetLabel",
                    )
                }
                val approved = deferred.await()
                confirmationDeferred = null
                service.setAutomationOverlayVisible(true, "$step/${PhoneControlSafety.MAX_STEPS}", null)
                _state.update {
                    it.copy(
                        phase = PhoneControlPhase.RUNNING,
                        pendingConfirmation = null,
                    )
                }
                if (!approved) {
                    appendLog(
                        history,
                        StepLogEntry(
                            stepNumber = step,
                            actionLabel = decision.action.name,
                            targetLabel = targetLabel,
                            reason = "Cancelled by user (${confirmReq.category})",
                            executed = false,
                            verified = true,
                            detail = "You declined the ${confirmReq.category.lowercase()} action.",
                            modelUsed = decision.modelUsed,
                            latencyMs = decision.latencyMs,
                        ),
                    )
                    finish(PhoneControlPhase.STOPPED, "Stopped: you declined ${confirmReq.category.lowercase()} on \"$targetLabel\".")
                    return
                }
            }

            // Execute chosen fixed action.
            val execution = when (decision.action) {
                PhoneActionType.READ_SCREEN -> ExecutionOutcome(true, "Captured screen snapshot.")
                PhoneActionType.TAP -> {
                    val node = targetNode ?: ExecutionOutcome(false, "Target node missing.").let {
                        appendLog(
                            history,
                            StepLogEntry(step, "TAP", targetLabel, decision.reason, false, false, it.detail, decision.modelUsed, decision.latencyMs),
                        )
                        continue
                    }
                    service.performTap(node)
                }
                PhoneActionType.TYPE -> {
                    val node = targetNode ?: ExecutionOutcome(false, "Target node missing.").let {
                        appendLog(
                            history,
                            StepLogEntry(step, "TYPE", targetLabel, decision.reason, false, false, it.detail, decision.modelUsed, decision.latencyMs),
                        )
                        continue
                    }
                    service.performType(node, decision.text)
                }
                PhoneActionType.SCROLL -> service.performScroll(decision.direction)
                PhoneActionType.GO_BACK -> service.performGoBack()
                PhoneActionType.OPEN_APP -> service.performOpenApp(decision.appName)
                PhoneActionType.DONE, PhoneActionType.STOP -> ExecutionOutcome(true, "Done")
            }

            // Settle briefly, re-read screen, block if sensitive appeared, and verify honestly.
            delay(if (decision.action == PhoneActionType.OPEN_APP) 900L else 550L)
            val after = service.captureSnapshot()
            _state.update { it.copy(activePackage = after.packageName) }

            val sensitiveAfter = PhoneControlSafety.checkSensitiveScreen(after)
            if (sensitiveAfter.blocked) {
                appendLog(
                    history,
                    StepLogEntry(
                        stepNumber = step,
                        actionLabel = decision.action.name,
                        targetLabel = targetLabel,
                        reason = decision.reason,
                        executed = execution.executed,
                        verified = false,
                        detail = "Entered protected screen: ${sensitiveAfter.reason}",
                        modelUsed = decision.modelUsed,
                        latencyMs = decision.latencyMs,
                    ),
                )
                finish(PhoneControlPhase.BLOCKED_SENSITIVE, sensitiveAfter.reason)
                return
            }

            val verification = PhoneControlSafety.verifyOutcome(decision, before, after, execution)
            val detailWithFallback = buildString {
                append(verification.detail)
                if (!decision.fallbackReason.isNullOrBlank()) {
                    append(" [fallback: ${decision.fallbackReason}]")
                }
            }
            appendLog(
                history,
                StepLogEntry(
                    stepNumber = step,
                    actionLabel = decision.action.name,
                    targetLabel = targetLabel,
                    reason = decision.reason,
                    executed = execution.executed,
                    verified = verification.verified,
                    detail = detailWithFallback,
                    modelUsed = decision.modelUsed,
                    latencyMs = decision.latencyMs,
                ),
            )
        }

        finish(
            PhoneControlPhase.STOPPED,
            "Reached max limit of ${PhoneControlSafety.MAX_STEPS} steps without finishing.",
        )
    }

    private fun appendLog(history: MutableList<StepLogEntry>, entry: StepLogEntry) {
        history.add(entry)
        _state.update { it.copy(logs = history.toList()) }
    }

    private fun finish(phase: PhoneControlPhase, message: String) {
        ItachiAccessibilityService.instance?.setAutomationOverlayVisible(false)
        _state.update {
            it.copy(
                phase = phase,
                pendingConfirmation = null,
                statusMessage = message,
            )
        }
    }
}
