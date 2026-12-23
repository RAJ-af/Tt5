package com.example.core

import java.util.Locale

enum class AutonomyMode(val label: String, val summary: String) {
    OBSERVER("Observer", "Read permitted data, analyze, and recommend only."),
    BALANCED("Balanced", "Run approved low-impact routines automatically."),
    AUTONOMOUS("Autonomous", "Execute authorized workflows within limits."),
}

enum class DisciplineMode(val label: String, val summary: String) {
    DISABLED("Disabled", "No focus interventions or nudges."),
    GENTLE("Gentle", "Quiet reminders only when urgent work remains."),
    CONTEXTUAL("Contextual", "Explains the conflict and proposes a next step."),
    ENFORCEMENT("Authorized", "Permitted reversible actions (pause/minimize guide)."),
}

enum class ResourceProfile(val label: String, val summary: String) {
    LITE("Lite", "Minimal motion, zero blur, cloud inference, low RAM."),
    BALANCED("Balanced", "Adaptive motion and normal refresh pacing."),
    PERFORMANCE("Performance", "Full optical assembly transitions and rich reveals."),
    BATTERY_SAVER("Battery Saver", "Suspended idle animation and conservative sync."),
}

enum class CoreTheme(val label: String, val summary: String) {
    ORIGINAL("Original Aperture", "Public-safe geometric cyan-graphite optical core."),
    THEMED_SHARINGAN("Themed Optical", "Personal build: 3-tomoe standard & 3-blade advanced."),
}

enum class VoiceLanguage(val label: String, val localeTag: String) {
    ENGLISH("English (IN)", "en-IN"),
    HINDI("Hindi", "hi-IN"),
    HINGLISH("Hinglish", "en-IN"),
}

enum class PresenceMode(val label: String, val suppressSpeech: Boolean) {
    NORMAL("Active", false),
    QUIET("Quiet", true),
    DND("DND", true),
    RECORDING("Recording", true),
    MEETING("Meeting", true),
    GAMING("Gaming", true),
    PRIVACY("Privacy", true),
}

enum class OpticalCoreState {
    DORMANT,
    IDLE,
    LISTENING,
    FAST_THINKING,
    DEEP_REASONING,
    EXECUTING,
    SPEAKING,
    VERIFIED,
    WARNING,
}

enum class StartupPhase(val label: String) {
    DORMANT("Standby"),
    INITIAL_ACTIVATION("Core wake"),
    ASSEMBLY("Assembling optics"),
    ALIGNMENT("Aligning modules"),
    OPTICAL_ACTIVATION("Activating lens"),
    READINESS("Checking readiness"),
    GREETING("Preparing brief"),
    AMBIENT("Ready"),
}

enum class TaskStatus(val label: String) {
    QUEUED("Queued"),
    PLANNED("Planned"),
    WAITING_FOR_APPROVAL("Needs Approval"),
    RUNNING("Running"),
    VERIFYING("Verifying"),
    SUCCEEDED("Verified"),
    BLOCKED("Blocked"),
    FAILED("Failed"),
    CANCELLED("Cancelled"),
}

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent"),
}

enum class RoutingPath(val label: String) {
    FAST("FAST"),
    DEEP("DEEP"),
    SYSTEM("SYS"),
}

enum class MemoryCategory(val label: String) {
    PROJECT("Project"),
    DECISION("Decision"),
    SPONSOR("Sponsor"),
    PERSON("Person"),
    VIDEO("Video"),
    PAYMENT("Payment"),
    DELIVERABLE("Deliverable"),
    WORKFLOW("Workflow"),
}

enum class ConfirmationStatus(val label: String) {
    CONFIRMED("Confirmed"),
    SUGGESTED("Suggested"),
    ESTIMATE("Estimate"),
    SUPERSEDED("Superseded"),
}

enum class VideoStage(val label: String) {
    IDEA("Idea"),
    RESEARCH("Research"),
    SCRIPT("Script"),
    RECORDING("Recording"),
    EDITING("Editing"),
    THUMBNAIL("Thumbnail"),
    SEO("SEO"),
    APPROVAL("Approval"),
    SCHEDULED("Scheduled"),
    PUBLISHED("Published"),
    ANALYSIS("Analysis"),
}

enum class InvoiceStatus(val label: String) {
    NOT_SENT("Not sent"),
    DRAFTED("Drafted"),
    SENT("Sent"),
    OVERDUE("Overdue"),
}

enum class PaymentStatus(val label: String) {
    EXPECTED("Expected"),
    INVOICED("Invoiced"),
    PROMISED("Promised"),
    CONFIRMED_PAID("Confirmed Paid"),
}

enum class DealConfirmation(val label: String) {
    CONFIRMED("Confirmed"),
    PENDING_REVIEW("Pending Review"),
    NEGOTIATING("Negotiating"),
}

enum class PermissionDecision(val label: String) {
    ALLOWED("Allowed"),
    DENIED("Denied"),
    APPROVAL_REQUIRED("Approval Required"),
    BLOCKED_BY_MODE("Blocked by Mode"),
}

data class ConnectorSpec(
    val id: String,
    val name: String,
    val capability: String,
    val authState: String,
    val availableNow: Boolean,
    val detail: String,
)

val HONEST_CONNECTORS = listOf(
    ConnectorSpec(
        id = "firebase_ai",
        name = "Gemini (Firebase AI Logic)",
        capability = "Read/Reason/JSON",
        authState = "App Check Configured",
        availableNow = true,
        detail = "Primary: gemini-4-hydrogen (LOW) with automatic failover to gemini-3.5-flash-lite (MINIMAL). No API key bundled in APK.",
    ),
    ConnectorSpec(
        id = "firestore",
        name = "Cloud Firestore Memory",
        capability = "Read/Write (Per-User)",
        authState = "Google Sign-In Active",
        availableNow = true,
        detail = "Durable sync for tasks, memory, creator pipeline, sponsor deals, workflows, and immutable audit logs.",
    ),
    ConnectorSpec(
        id = "gmail",
        name = "Gmail Sponsor Threads",
        capability = "OAuth wired (read & draft)",
        authState = "Consent via Nexus",
        availableNow = true,
        detail = "Google Workspace OAuth2 reader is wired above (gmail.readonly, gmail.compose). Tap Authorize & Sync to connect; sending always requires approval.",
    ),
    ConnectorSpec(
        id = "calendar",
        name = "Google Calendar",
        capability = "OAuth wired (read)",
        authState = "Consent via Nexus",
        availableNow = true,
        detail = "Google Workspace OAuth2 reader is wired above (calendar.readonly). Tap Authorize & Sync to read upcoming events.",
    ),
    ConnectorSpec(
        id = "drive_sheets",
        name = "Google Drive & Sheets",
        capability = "OAuth wired (read)",
        authState = "Consent via Nexus",
        availableNow = true,
        detail = "Google Workspace OAuth2 reader is wired above (drive.readonly). Tap Authorize & Sync to list recent Drive files; JSON export also provides portable backup.",
    ),
    ConnectorSpec(
        id = "youtube",
        name = "YouTube / Studio API",
        capability = "OAuth wired (read)",
        authState = "Consent via Nexus",
        availableNow = true,
        detail = "Channel metadata/stats reader is wired above (youtube.readonly). Live CTR/retention still require YouTube Analytics API.",
    ),
    ConnectorSpec(
        id = "vidiq",
        name = "vidIQ Research",
        capability = "Unavailable",
        authState = "External API Key/MCP",
        availableNow = false,
        detail = "Subscription does not imply unrestricted API access. Gemini concept research avoids fabricated trend stats.",
    ),
    ConnectorSpec(
        id = "github",
        name = "GitHub Repositories",
        capability = "Not connected",
        authState = "OAuth Required",
        availableNow = false,
        detail = "Repository actions require explicit OAuth authorization and never push private code unattended.",
    ),
    ConnectorSpec(
        id = "assistant_import",
        name = "ChatGPT / Claude Decisions",
        capability = "Manual Import",
        authState = "Ready",
        availableNow = true,
        detail = "Paste exported decisions in Memory to extract confirmed commitments without scraping private sessions.",
    ),
)

data class DisciplineEvaluation(
    val shouldIntervene: Boolean,
    val severity: String,
    val rationale: String,
    val proposedAction: String,
)

object DisciplineEvaluator {
    fun evaluate(
        mode: DisciplineMode,
        presenceMode: PresenceMode,
        activityContext: String,
        isResearchRelated: Boolean,
        isPersonalBreak: Boolean,
        urgentTaskCount: Int,
        unsavedWorkRisk: Boolean,
    ): DisciplineEvaluation {
        if (mode == DisciplineMode.DISABLED) {
            return DisciplineEvaluation(false, "None", "Discipline mode is disabled.", "No action taken.")
        }
        if (presenceMode.suppressSpeech) {
            return DisciplineEvaluation(false, "Deferred", "Presence mode is ${presenceMode.label}.", "Suppress speech and hold notification.")
        }
        if (isPersonalBreak) {
            return DisciplineEvaluation(false, "Protected", "Owner is in protected personal time (e.g., 13:00–15:00).", "Respect rest window.")
        }
        if (isResearchRelated) {
            return DisciplineEvaluation(false, "Allowed", "Activity appears tied to legitimate creator research ($activityContext).", "No interruption.")
        }
        if (urgentTaskCount == 0) {
            return DisciplineEvaluation(false, "Low", "No urgent commitments pending right now.", "Stay ambient.")
        }
        if (unsavedWorkRisk) {
            return DisciplineEvaluation(true, "Protected", "Urgent work remains ($urgentTaskCount), but unsaved work detected.", "Gentle reminder only — never close app.")
        }
        return when (mode) {
            DisciplineMode.GENTLE -> DisciplineEvaluation(
                true, "Gentle",
                "$urgentTaskCount urgent task(s) remain while on $activityContext.",
                "Show quiet reminder chip only."
            )
            DisciplineMode.CONTEXTUAL -> DisciplineEvaluation(
                true, "Contextual",
                "$urgentTaskCount urgent task(s) pending; $activityContext does not match active project context.",
                "Explain trade-off and offer one-tap return to Studio."
            )
            DisciplineMode.ENFORCEMENT -> DisciplineEvaluation(
                true, "Reversible",
                "Authorized enforcement active with $urgentTaskCount urgent task(s) due.",
                "Reversible step: pause media / guide back to active workspace. Immediate owner override stays available."
            )
            DisciplineMode.DISABLED -> DisciplineEvaluation(false, "None", "Disabled.", "None.")
        }
    }
}

sealed interface FastCommandResult {
    data class SwitchPresence(val mode: PresenceMode) : FastCommandResult
    data class SwitchCoreTheme(val theme: CoreTheme) : FastCommandResult
    data class SwitchDiscipline(val mode: DisciplineMode) : FastCommandResult
    data class QuickTask(val title: String) : FastCommandResult
    data class SummarizeStatus(val topic: String) : FastCommandResult
    data class ToggleTheme(val dark: Boolean) : FastCommandResult
    data class OpenDestination(val index: Int, val label: String) : FastCommandResult
    data object NotFastPath : FastCommandResult
}

object FastPathRouter {
    fun classify(input: String): FastCommandResult {
        val raw = input.trim()
        val lower = raw.lowercase(Locale.ROOT)
        if (raw.isBlank()) return FastCommandResult.NotFastPath

        return when {
            lower in listOf("recording mode", "start recording", "i'm recording", "quiet for recording") ->
                FastCommandResult.SwitchPresence(PresenceMode.RECORDING)
            lower in listOf("meeting mode", "in a meeting") ->
                FastCommandResult.SwitchPresence(PresenceMode.MEETING)
            lower in listOf("quiet mode", "be quiet", "shh", "silence") ->
                FastCommandResult.SwitchPresence(PresenceMode.QUIET)
            lower in listOf("dnd", "do not disturb") ->
                FastCommandResult.SwitchPresence(PresenceMode.DND)
            lower in listOf("gaming mode") ->
                FastCommandResult.SwitchPresence(PresenceMode.GAMING)
            lower in listOf("normal mode", "active mode", "resume voice", "unmute") ->
                FastCommandResult.SwitchPresence(PresenceMode.NORMAL)
            lower.contains("mangekyo") || lower.contains("sharingan") || lower.contains("themed mode") ->
                FastCommandResult.SwitchCoreTheme(CoreTheme.THEMED_SHARINGAN)
            lower.contains("original core") || lower.contains("aperture mode") || lower.contains("public mode") ->
                FastCommandResult.SwitchCoreTheme(CoreTheme.ORIGINAL)
            lower.startsWith("add task:") || lower.startsWith("remind me to ") || lower.startsWith("task:") -> {
                val clean = raw
                    .removePrefix("add task:").removePrefix("Add task:")
                    .removePrefix("task:").removePrefix("Task:")
                    .removePrefix("remind me to ").removePrefix("Remind me to ")
                    .trim()
                if (clean.length in 2..150) FastCommandResult.QuickTask(clean) else FastCommandResult.NotFastPath
            }
            lower in listOf("light mode", "light theme") -> FastCommandResult.ToggleTheme(false)
            lower in listOf("dark mode", "dark theme") -> FastCommandResult.ToggleTheme(true)
            lower in listOf("open studio", "go to studio", "pipeline") -> FastCommandResult.OpenDestination(1, "Studio")
            lower in listOf("open memory", "go to memory", "show tasks", "open tasks") -> FastCommandResult.OpenDestination(2, "Memory")
            lower in listOf("open control", "settings", "control center") -> FastCommandResult.OpenDestination(3, "Control Center")
            lower in listOf("what's pending", "status", "daily summary", "what should i do today", "check status") ->
                FastCommandResult.SummarizeStatus("daily")
            lower in listOf("disable discipline", "focus off") ->
                FastCommandResult.SwitchDiscipline(DisciplineMode.DISABLED)
            else -> FastCommandResult.NotFastPath
        }
    }

    fun isDeepReasoningPrompt(input: String): Boolean {
        val lower = input.lowercase(Locale.ROOT)
        val deepMarkers = listOf(
            "analyze", "analyse", "compare", "strategy", "plan", "architecture",
            "script", "research", "concept", "sponsor", "negotiate", "invoice",
            "why", "debug", "predict", "risk", "conflict", "roadmap", "trade-off",
            "mangekyo", "deep", "detailed", "breakdown",
        )
        return rawWordCount(input) >= 12 || deepMarkers.any { it in lower }
    }

    private fun rawWordCount(input: String): Int =
        input.trim().split(Regex("\\s+")).count { it.isNotBlank() }
}

inline fun <reified T : Enum<T>> safeEnum(raw: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: fallback
