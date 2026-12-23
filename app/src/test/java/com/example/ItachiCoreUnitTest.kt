package com.example

import com.example.core.CoreTheme
import com.example.core.DisciplineEvaluator
import com.example.core.DisciplineMode
import com.example.core.FastCommandResult
import com.example.core.FastPathRouter
import com.example.core.GuardianBus
import com.example.core.PredictEngine
import com.example.core.PresenceMode
import com.example.core.RiskSeverity
import com.example.core.StorageSnapshot
import com.example.core.TelemetryCalculator
import com.example.data.ConnectorErrorKind
import com.example.data.CreatorVideo
import com.example.data.ItachiTask
import com.example.data.NexusWorkspaceClient
import com.example.data.SponsorDeal
import com.example.data.TelemetrySample
import com.example.service.BriefingScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ItachiCoreUnitTest {

    @Test
    fun fastPathRouter_classifiesPresenceCoreTaskAndSummary() {
        assertEquals(
            FastCommandResult.SwitchPresence(PresenceMode.RECORDING),
            FastPathRouter.classify("Recording mode"),
        )
        assertEquals(
            FastCommandResult.SwitchCoreTheme(CoreTheme.THEMED_SHARINGAN),
            FastPathRouter.classify("Switch to sharingan mode"),
        )
        assertEquals(
            FastCommandResult.SwitchCoreTheme(CoreTheme.ORIGINAL),
            FastPathRouter.classify("Original core"),
        )
        assertEquals(
            FastCommandResult.QuickTask("Review thumbnail draft"),
            FastPathRouter.classify("Add task: Review thumbnail draft"),
        )
        assertEquals(
            FastCommandResult.SummarizeStatus("daily"),
            FastPathRouter.classify("What should I do today"),
        )
        assertEquals(
            FastCommandResult.NotFastPath,
            FastPathRouter.classify("Draft an angle comparing local LLMs versus cloud APIs"),
        )
    }

    @Test
    fun fastPathRouter_detectsDeepReasoningPrompts() {
        assertTrue(FastPathRouter.isDeepReasoningPrompt("Analyze this sponsor deal risk"))
        assertTrue(FastPathRouter.isDeepReasoningPrompt("one two three four five six seven eight nine ten eleven twelve"))
        assertFalse(FastPathRouter.isDeepReasoningPrompt("Hello"))
    }

    @Test
    fun fastPathRouter_routesYouTubeGoogleAndAppsInEnglishAndHinglish() {
        // YouTube search (English + Hinglish)
        assertEquals(
            FastCommandResult.YouTubeSearch("Kotlin Compose"),
            FastPathRouter.classify("open YouTube and search Kotlin Compose"),
        )
        assertEquals(
            FastCommandResult.YouTubeSearch("lofi beats"),
            FastPathRouter.classify("youtube kholo aur lofi beats search karo"),
        )
        assertEquals(
            FastCommandResult.YouTubeSearch("M4 review"),
            FastPathRouter.classify("youtube pe M4 review dhundo"),
        )
        assertEquals(
            FastCommandResult.YouTubeSearch("AI news"),
            FastPathRouter.classify("AI news youtube par search karo"),
        )

        // Google search (English + Hinglish)
        assertEquals(
            FastCommandResult.GoogleSearch("Android Studio download"),
            FastPathRouter.classify("open Google and search Android Studio download"),
        )
        assertEquals(
            FastCommandResult.GoogleSearch("weather Delhi"),
            FastPathRouter.classify("google pe weather Delhi search karo"),
        )
        assertEquals(
            FastCommandResult.GoogleSearch("latest Pixel specs"),
            FastPathRouter.classify("search Google for latest Pixel specs"),
        )

        // Installed apps (English + Hinglish)
        assertEquals(
            FastCommandResult.OpenApp("Spotify"),
            FastPathRouter.classify("open Spotify"),
        )
        assertEquals(
            FastCommandResult.OpenApp("WhatsApp"),
            FastPathRouter.classify("WhatsApp kholo"),
        )
        assertEquals(
            FastCommandResult.OpenApp("YouTube"),
            FastPathRouter.classify("open YouTube"),
        )

        // Internal routes & normal AI prompts stay unaffected
        assertEquals(
            FastCommandResult.OpenDestination(1, "Studio"),
            FastPathRouter.classify("open studio"),
        )
        assertEquals(
            FastCommandResult.NotFastPath,
            FastPathRouter.classify("open a discussion about sponsor pricing"),
        )
        assertEquals(
            FastCommandResult.NotFastPath,
            FastPathRouter.classify("search my memories for sponsor deadline"),
        )
    }

    @Test
    fun disciplineEvaluator_respectsProtectionAndOverrides() {
        val disabled = DisciplineEvaluator.evaluate(
            mode = DisciplineMode.DISABLED,
            presenceMode = PresenceMode.NORMAL,
            activityContext = "YouTube",
            isResearchRelated = false,
            isPersonalBreak = false,
            urgentTaskCount = 3,
            unsavedWorkRisk = false,
        )
        assertFalse(disabled.shouldIntervene)

        val quiet = DisciplineEvaluator.evaluate(
            mode = DisciplineMode.ENFORCEMENT,
            presenceMode = PresenceMode.RECORDING,
            activityContext = "YouTube",
            isResearchRelated = false,
            isPersonalBreak = false,
            urgentTaskCount = 2,
            unsavedWorkRisk = false,
        )
        assertFalse(quiet.shouldIntervene)
        assertEquals("Deferred", quiet.severity)

        val personalBreak = DisciplineEvaluator.evaluate(
            mode = DisciplineMode.ENFORCEMENT,
            presenceMode = PresenceMode.NORMAL,
            activityContext = "YouTube",
            isResearchRelated = false,
            isPersonalBreak = true,
            urgentTaskCount = 2,
            unsavedWorkRisk = false,
        )
        assertFalse(personalBreak.shouldIntervene)
        assertEquals("Protected", personalBreak.severity)

        val research = DisciplineEvaluator.evaluate(
            mode = DisciplineMode.CONTEXTUAL,
            presenceMode = PresenceMode.NORMAL,
            activityContext = "YouTube Studio",
            isResearchRelated = true,
            isPersonalBreak = false,
            urgentTaskCount = 2,
            unsavedWorkRisk = false,
        )
        assertFalse(research.shouldIntervene)

        val unsaved = DisciplineEvaluator.evaluate(
            mode = DisciplineMode.ENFORCEMENT,
            presenceMode = PresenceMode.NORMAL,
            activityContext = "Video Editor",
            isResearchRelated = false,
            isPersonalBreak = false,
            urgentTaskCount = 2,
            unsavedWorkRisk = true,
        )
        assertTrue(unsaved.shouldIntervene)
        assertEquals("Protected", unsaved.severity)

        val contextual = DisciplineEvaluator.evaluate(
            mode = DisciplineMode.CONTEXTUAL,
            presenceMode = PresenceMode.NORMAL,
            activityContext = "Social feed",
            isResearchRelated = false,
            isPersonalBreak = false,
            urgentTaskCount = 1,
            unsavedWorkRisk = false,
        )
        assertTrue(contextual.shouldIntervene)
        assertEquals("Contextual", contextual.severity)
    }

    @Test
    fun predictEngine_detectsCriticalAndWarningRisksInPriorityOrder() {
        val tasks = listOf(
            ItachiTask(id = "t1", title = "Send contract", status = "WAITING_FOR_APPROVAL", priority = "URGENT"),
            ItachiTask(id = "t2", title = "Finalize edit", status = "QUEUED", priority = "URGENT"),
            ItachiTask(id = "t3", title = "Record B-roll", status = "RUNNING", priority = "URGENT"),
        )
        val videos = listOf(
            CreatorVideo(id = "v1", title = "Snapdragon Review", stage = "EDITING", blocker = "Missing benchmark footage"),
            CreatorVideo(id = "v2", title = "AI Local Setup", stage = "SEO"),
        )
        val sponsors = listOf(
            SponsorDeal(
                id = "s1",
                brand = "AcmeTech",
                deliverable = "60s integration",
                amountInr = 45000L,
                invoiceStatus = "OVERDUE",
                paymentStatus = "INVOICED",
                confirmationStatus = "CONFIRMED",
            ),
            SponsorDeal(
                id = "s2",
                brand = "NovaGear",
                deliverable = "Dedicated review",
                confirmationStatus = "PENDING_REVIEW",
            ),
        )

        val criticalStorageRisks = PredictEngine.analyze(
            tasks = tasks,
            videos = videos,
            sponsors = sponsors,
            storage = StorageSnapshot(freeGb = 2.1, totalGb = 128.0),
        )
        assertEquals(RiskSeverity.CRITICAL, criticalStorageRisks.first().severity)
        assertTrue(criticalStorageRisks.any { it.id == "low_storage" && it.severity == RiskSeverity.CRITICAL })
        assertTrue(criticalStorageRisks.any { it.id == "pending_approvals" })
        assertTrue(criticalStorageRisks.any { it.id == "blocker_v1" && it.severity == RiskSeverity.CRITICAL })
        assertTrue(criticalStorageRisks.any { it.id == "overdue_s1" && it.severity == RiskSeverity.CRITICAL })
        assertTrue(criticalStorageRisks.any { it.id == "review_s2" && it.severity == RiskSeverity.WARNING })
        assertTrue(criticalStorageRisks.any { it.id == "urgent_overload" && it.severity == RiskSeverity.WARNING })
        assertTrue(criticalStorageRisks.any { it.id == "thumb_v2" && it.severity == RiskSeverity.INFO })

        val warningStorageRisks = PredictEngine.analyze(
            tasks = emptyList(),
            videos = emptyList(),
            sponsors = emptyList(),
            storage = StorageSnapshot(freeGb = 5.4, totalGb = 128.0),
        )
        assertEquals(1, warningStorageRisks.size)
        assertEquals(RiskSeverity.WARNING, warningStorageRisks.first().severity)
    }

    @Test
    fun telemetryCalculator_computesPercentilesStageSummariesAndBudgetGuard() {
        assertEquals(0L, TelemetryCalculator.percentile(emptyList(), 50.0))
        val values = listOf(100L, 400L, 200L, 500L, 300L)
        assertEquals(300L, TelemetryCalculator.percentile(values, 50.0))
        assertEquals(500L, TelemetryCalculator.percentile(values, 95.0))

        val samples = listOf(
            TelemetrySample(id = "1", stage = "CORTEX", latencyMs = 1200L, outcome = "OK"),
            TelemetrySample(id = "2", stage = "CORTEX", latencyMs = 2400L, outcome = "FALLBACK"),
            TelemetrySample(id = "3", stage = "CORTEX", latencyMs = 0L, outcome = "ERROR"),
            TelemetrySample(id = "4", stage = "NEXUS", latencyMs = 600L, outcome = "OK"),
        )
        val summary = TelemetryCalculator.summarizeByStage(samples)
        assertEquals(2, summary.size)
        val cortex = summary.first { it.stage == "CORTEX" }
        assertEquals(3, cortex.count)
        assertEquals(1200L, cortex.p50Ms)
        assertEquals(2400L, cortex.p95Ms)
        assertEquals(1, cortex.fallbackCount)
        assertEquals(1, cortex.errorCount)

        assertFalse(TelemetryCalculator.isBudgetBlocked(spendingLimitInr = 0L, estimatedCostInr = 0.0))
        assertTrue(TelemetryCalculator.isBudgetBlocked(spendingLimitInr = 0L, estimatedCostInr = 0.01))
        assertFalse(TelemetryCalculator.isBudgetBlocked(spendingLimitInr = 100L, estimatedCostInr = 45.0))
    }

    @Test
    fun guardianBus_emergencyStopIncrementsEpochAndClearsCleanly() {
        GuardianBus.clearHalt()
        val initialEpoch = GuardianBus.stopEpoch.value
        assertFalse(GuardianBus.emergencyHalted.value)

        GuardianBus.triggerEmergencyStop("Unit test stop")
        assertTrue(GuardianBus.emergencyHalted.value)
        assertEquals(initialEpoch + 1L, GuardianBus.stopEpoch.value)
        assertEquals("Unit test stop", GuardianBus.lastStopReason.value)
        assertTrue(GuardianBus.excludedSensitiveCategories.isNotEmpty())

        GuardianBus.clearHalt()
        assertFalse(GuardianBus.emergencyHalted.value)
    }

    @Test
    fun nexusWorkspaceClient_classifiesHttpErrorKindsHonesty() {
        val unauth = NexusWorkspaceClient.classifyHttpError(401, "gmail", "Invalid credentials")
        assertFalse(unauth.succeeded)
        assertEquals(ConnectorErrorKind.UNAUTHENTICATED, unauth.errorKind)

        val denied = NexusWorkspaceClient.classifyHttpError(403, "calendar", "Insufficient scope")
        assertEquals(ConnectorErrorKind.DENIED, denied.errorKind)

        val quota = NexusWorkspaceClient.classifyHttpError(429, "youtube", "Quota exceeded")
        assertEquals(ConnectorErrorKind.QUOTA, quota.errorKind)

        val transient = NexusWorkspaceClient.classifyHttpError(503, "drive_sheets", "Backend error")
        assertEquals(ConnectorErrorKind.TRANSIENT, transient.errorKind)

        val notFound = NexusWorkspaceClient.classifyHttpError(404, "gmail", "Not found")
        assertEquals(ConnectorErrorKind.UNAVAILABLE, notFound.errorKind)
    }

    @Test
    fun briefingScheduler_minutesUntilStaysWithinDailyRange() {
        val morning = BriefingScheduler.minutesUntil("09:00")
        val afternoon = BriefingScheduler.minutesUntil("15:00")
        val malformed = BriefingScheduler.minutesUntil("invalid")
        assertTrue(morning in 1L..1440L)
        assertTrue(afternoon in 1L..1440L)
        assertTrue(malformed in 1L..1440L)
    }
}
