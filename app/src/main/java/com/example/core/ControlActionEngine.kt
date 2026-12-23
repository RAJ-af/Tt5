package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.delay

enum class ControlActionId(
    val label: String,
    val description: String,
    val targetLabel: String,
) {
    OPEN_YOUTUBE_STUDIO("YouTube Studio", "Open channel studio or browser fallback", "studio.youtube.com"),
    OPEN_GMAIL("Gmail", "Open authorized inbox for sponsor review", "mail.google.com"),
    OPEN_CALENDAR("Calendar", "Open Google Calendar schedule", "calendar.google.com"),
    OPEN_DRIVE("Drive", "Open scripts, assets & recordings", "drive.google.com"),
    OPEN_CAMERA("Camera", "Launch device camera for recording", "ACTION_IMAGE_CAPTURE"),
    OPEN_MAPS("Maps Route", "Open location or route lookup", "geo:0,0"),
    SHARE_TO_EDITOR("Share to Editor", "Hand off project notes or media non-destructively", "Chooser"),
}

data class ControlExecutionResult(
    val succeeded: Boolean,
    val target: String,
    val evidence: String,
)

data class WorkflowRunStep(
    val index: Int,
    val title: String,
    val state: String, // PENDING, RUNNING, SUCCEEDED, CANCELLED, FAILED
    val note: String = "",
)

/**
 * CONTROL module: Intent/deep-link launcher and verified semantic workflow step runner.
 * Enforces GuardianBus emergency-stop checks between steps and never automates banking/OTP apps.
 */
object ControlActionEngine {
    fun executeIntentAction(
        context: Context,
        action: ControlActionId,
        payload: String = "",
    ): ControlExecutionResult {
        if (GuardianBus.emergencyHalted.value) {
            return ControlExecutionResult(false, action.targetLabel, "Blocked: Guardian Emergency Stop is active.")
        }
        val intent = when (action) {
            ControlActionId.OPEN_YOUTUBE_STUDIO ->
                Intent(Intent.ACTION_VIEW, Uri.parse("https://studio.youtube.com"))
            ControlActionId.OPEN_GMAIL ->
                Intent(Intent.ACTION_VIEW, Uri.parse("https://mail.google.com"))
            ControlActionId.OPEN_CALENDAR ->
                Intent(Intent.ACTION_VIEW, Uri.parse("https://calendar.google.com"))
            ControlActionId.OPEN_DRIVE ->
                Intent(Intent.ACTION_VIEW, Uri.parse("https://drive.google.com"))
            ControlActionId.OPEN_CAMERA ->
                Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA)
            ControlActionId.OPEN_MAPS -> {
                val query = Uri.encode(payload.ifBlank { "Studio" })
                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$query"))
            }
            ControlActionId.SHARE_TO_EDITOR -> {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, payload.ifBlank { "Itachi Creator Project Brief" })
                }
                Intent.createChooser(send, "Share to editing / notes app")
            }
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            ControlExecutionResult(
                succeeded = true,
                target = action.targetLabel,
                evidence = "Intent dispatched cleanly to Android handler.",
            )
        } catch (e: Exception) {
            ControlExecutionResult(
                succeeded = false,
                target = action.targetLabel,
                evidence = "No compatible handler found: ${e.localizedMessage ?: "unavailable"}",
            )
        }
    }

    /**
     * Walks through a semantic workflow checklist locally as a SIMULATION.
     * Enforces GuardianBus emergency-stop checks between steps and never claims
     * external app actions were checked or verified.
     */
    suspend fun runWorkflowSteps(
        steps: List<String>,
        verificationLabel: String,
        onProgress: (List<WorkflowRunStep>) -> Unit,
    ): ControlExecutionResult {
        val state = steps.mapIndexed { idx, s -> WorkflowRunStep(idx + 1, s, "PENDING") }.toMutableList()
        if (state.isEmpty()) {
            return ControlExecutionResult(false, "Workflow Simulation", "No executable steps defined.")
        }
        onProgress(state.toList())
        for (i in state.indices) {
            if (GuardianBus.emergencyHalted.value) {
                for (j in i until state.size) {
                    state[j] = state[j].copy(state = "CANCELLED", note = "Halted by Guardian Stop")
                }
                onProgress(state.toList())
                return ControlExecutionResult(false, "Workflow Simulation", "Simulation cancelled at step ${i + 1} by Emergency Stop.")
            }
            state[i] = state[i].copy(state = "RUNNING", note = "Simulation step in progress")
            onProgress(state.toList())
            delay(350L)
            state[i] = state[i].copy(state = "SIMULATED", note = "Simulation only — no external action checked")
            onProgress(state.toList())
        }
        val checkHint = if (verificationLabel.isNotBlank()) " Planned check: $verificationLabel." else ""
        return ControlExecutionResult(
            succeeded = true,
            target = "Workflow Simulation (${state.size} steps)",
            evidence = "Simulation complete (${state.size} step(s)). No real app action was checked.$checkHint",
        )
    }
}
