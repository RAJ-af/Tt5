package com.example.core

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.delay
import java.util.Locale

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

    private val knownAppPackages = mapOf(
        "youtube" to "com.google.android.youtube",
        "yt" to "com.google.android.youtube",
        "youtube studio" to "com.google.android.apps.youtube.creator",
        "yt studio" to "com.google.android.apps.youtube.creator",
        "chrome" to "com.android.chrome",
        "google" to "com.google.android.googlequicksearchbox",
        "gmail" to "com.google.android.gm",
        "calendar" to "com.google.android.calendar",
        "drive" to "com.google.android.apps.docs",
        "maps" to "com.google.android.apps.maps",
        "whatsapp" to "com.whatsapp",
        "instagram" to "com.instagram.android",
        "spotify" to "com.spotify.music",
        "telegram" to "org.telegram.messenger",
    )

    fun openYouTubeSearch(context: Context, rawQuery: String): ControlExecutionResult {
        if (GuardianBus.emergencyHalted.value) {
            return ControlExecutionResult(false, "YouTube search", "Blocked: Guardian Emergency Stop is active.")
        }
        val query = rawQuery.trim()
        if (query.isBlank()) {
            return ControlExecutionResult(false, "YouTube search", "Search query is empty.")
        }
        val encoded = Uri.encode(query)
        val webUri = Uri.parse("https://www.youtube.com/results?search_query=$encoded")

        // 1. Try YouTube app directly via ACTION_VIEW deep link
        val appViewIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
            setPackage("com.google.android.youtube")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(appViewIntent)
            return ControlExecutionResult(
                succeeded = true,
                target = "YouTube app",
                evidence = "Opened YouTube search results for \"$query\".",
            )
        } catch (_: Exception) {
            // Try ACTION_SEARCH directly against YouTube app next
        }

        val appSearchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(appSearchIntent)
            return ControlExecutionResult(
                succeeded = true,
                target = "YouTube app",
                evidence = "Opened YouTube search results for \"$query\".",
            )
        } catch (_: Exception) {
            // Fall back to browser below
        }

        // 2. Fall back to browser
        val browserIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(browserIntent)
            ControlExecutionResult(
                succeeded = true,
                target = "Browser (YouTube)",
                evidence = "YouTube app unavailable — opened browser search results for \"$query\".",
            )
        } catch (e: Exception) {
            ControlExecutionResult(
                succeeded = false,
                target = "YouTube search",
                evidence = "Could not open YouTube app or browser for \"$query\": ${e.localizedMessage ?: "no handler found"}",
            )
        }
    }

    fun openGoogleSearch(context: Context, rawQuery: String): ControlExecutionResult {
        if (GuardianBus.emergencyHalted.value) {
            return ControlExecutionResult(false, "Google search", "Blocked: Guardian Emergency Stop is active.")
        }
        val query = rawQuery.trim()
        if (query.isBlank()) {
            return ControlExecutionResult(false, "Google search", "Search query is empty.")
        }
        val encoded = Uri.encode(query)
        val webUri = Uri.parse("https://www.google.com/search?q=$encoded")

        // 1. Try native Google/system web search Intent first
        val webSearchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(webSearchIntent)
            return ControlExecutionResult(
                succeeded = true,
                target = "Google search",
                evidence = "Opened Google search results for \"$query\".",
            )
        } catch (_: Exception) {
            // Fall back to browser URL below
        }

        // 2. Fall back to browser
        val browserIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(browserIntent)
            ControlExecutionResult(
                succeeded = true,
                target = "Browser (Google)",
                evidence = "Google search app unavailable — opened browser search results for \"$query\".",
            )
        } catch (e: Exception) {
            ControlExecutionResult(
                succeeded = false,
                target = "Google search",
                evidence = "Could not open Google search or browser for \"$query\": ${e.localizedMessage ?: "no handler found"}",
            )
        }
    }

    fun openInstalledApp(context: Context, rawAppName: String): ControlExecutionResult {
        if (GuardianBus.emergencyHalted.value) {
            return ControlExecutionResult(false, rawAppName, "Blocked: Guardian Emergency Stop is active.")
        }
        val requested = rawAppName.trim()
        if (requested.isBlank()) {
            return ControlExecutionResult(false, "App launcher", "App name is empty.")
        }
        val targetLower = requested.lowercase(Locale.ROOT)
        val pm = context.packageManager

        // 1. Try known package alias first
        knownAppPackages[targetLower]?.let { pkg ->
            val launch = pm.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null) {
                return try {
                    context.startActivity(launch)
                    ControlExecutionResult(
                        succeeded = true,
                        target = requested,
                        evidence = "Opened $requested ($pkg).",
                    )
                } catch (e: Exception) {
                    ControlExecutionResult(
                        succeeded = false,
                        target = pkg,
                        evidence = "Found $requested ($pkg), but launching failed: ${e.localizedMessage ?: "unknown error"}",
                    )
                }
            }
        }

        // 2. Query installed launcher apps and match label
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
        } catch (e: Exception) {
            return ControlExecutionResult(
                succeeded = false,
                target = requested,
                evidence = "Unable to inspect installed apps: ${e.localizedMessage ?: "permission or system error"}",
            )
        }

        val labeled = resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = try {
                info.loadLabel(pm).toString().trim()
            } catch (_: Exception) {
                ""
            }
            if (label.isBlank()) null else (pkg to label)
        }

        val bestMatch = labeled.firstOrNull { (_, label) -> label.lowercase(Locale.ROOT) == targetLower }
            ?: labeled.firstOrNull { (_, label) -> label.lowercase(Locale.ROOT).startsWith(targetLower) }
            ?: labeled.firstOrNull { (_, label) -> label.lowercase(Locale.ROOT).contains(targetLower) }
            ?: return ControlExecutionResult(
                succeeded = false,
                target = requested,
                evidence = "App \"$requested\" is not installed or has no launchable activity.",
            )

        val (pkg, label) = bestMatch
        val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return ControlExecutionResult(
            succeeded = false,
            target = label,
            evidence = "Found \"$label\" ($pkg), but Android returned no launch intent.",
        )

        return try {
            context.startActivity(launchIntent)
            ControlExecutionResult(
                succeeded = true,
                target = label,
                evidence = "Opened $label ($pkg).",
            )
        } catch (e: Exception) {
            ControlExecutionResult(
                succeeded = false,
                target = label,
                evidence = "Failed to launch \"$label\" ($pkg): ${e.localizedMessage ?: "unknown error"}",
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
