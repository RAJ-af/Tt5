package com.example.core

import android.os.Environment
import android.os.StatFs
import com.example.data.CreatorVideo
import com.example.data.ItachiTask
import com.example.data.SponsorDeal

enum class RiskSeverity(val label: String) {
    CRITICAL("Critical"),
    WARNING("Warning"),
    INFO("Info"),
}

data class PredictedRisk(
    val id: String,
    val title: String,
    val evidence: String,
    val affectedWork: String,
    val proposedSolution: String,
    val severity: RiskSeverity,
    val quickTaskTitle: String,
)

data class StorageSnapshot(
    val freeGb: Double,
    val totalGb: Double,
)

/**
 * Deterministic risk prediction engine inspecting real creator pipeline records,
 * sponsor commitments, task backlog, and live Android device storage (StatFs).
 */
object PredictEngine {
    fun readDeviceStorage(): StorageSnapshot? {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
            val totalBytes = stat.blockCountLong * stat.blockSizeLong
            StorageSnapshot(
                freeGb = freeBytes / (1024.0 * 1024.0 * 1024.0),
                totalGb = totalBytes / (1024.0 * 1024.0 * 1024.0),
            )
        } catch (_: Exception) {
            null
        }
    }

    fun analyze(
        tasks: List<ItachiTask>,
        videos: List<CreatorVideo>,
        sponsors: List<SponsorDeal>,
        storage: StorageSnapshot? = null,
    ): List<PredictedRisk> {
        val risks = mutableListOf<PredictedRisk>()

        // 1. Live low-storage warning for video recording/editing
        if (storage != null && storage.freeGb < 8.0) {
            risks += PredictedRisk(
                id = "low_storage",
                title = "Low Recording Storage",
                evidence = String.format("%.1f GB free of %.0f GB", storage.freeGb, storage.totalGb),
                affectedWork = "4K screen/camera capture & Media exports",
                proposedSolution = "Archive finished renders or offload old raw clips before recording.",
                severity = if (storage.freeGb < 3.0) RiskSeverity.CRITICAL else RiskSeverity.WARNING,
                quickTaskTitle = "Clear old renders to free storage",
            )
        }

        // 2. Tasks stuck waiting for owner approval
        val awaitingApproval = tasks.filter { it.status == "WAITING_FOR_APPROVAL" }
        if (awaitingApproval.isNotEmpty()) {
            risks += PredictedRisk(
                id = "pending_approvals",
                title = "${awaitingApproval.size} Action(s) Awaiting Approval",
                evidence = awaitingApproval.take(2).joinToString(", ") { it.title },
                affectedWork = "Blocked workflow execution",
                proposedSolution = "Review and approve or cancel in Memory → Tasks.",
                severity = RiskSeverity.WARNING,
                quickTaskTitle = "",
            )
        }

        // 3. Videos missing thumbnails late in the pipeline
        val lateNoThumb = videos.filter {
            it.stage in listOf("EDITING", "SEO", "APPROVAL", "SCHEDULED")
        }
        lateNoThumb.forEach { video ->
            if (video.stage == "SEO" || video.stage == "APPROVAL") {
                risks += PredictedRisk(
                    id = "thumb_${video.id}",
                    title = "Pre-Publish Packaging Check",
                    evidence = "\"${video.title}\" is at ${video.stage} stage.",
                    affectedWork = video.title,
                    proposedSolution = "Verify final thumbnail, title, and sponsor mention before scheduling.",
                    severity = RiskSeverity.INFO,
                    quickTaskTitle = "Verify thumbnail & SEO for ${video.title.take(36)}",
                )
            }
        }

        // 4. Videos with explicit blockers
        videos.filter { it.blocker.isNotBlank() && it.stage !in listOf("PUBLISHED", "ANALYSIS") }.forEach { video ->
            risks += PredictedRisk(
                id = "blocker_${video.id}",
                title = "Production Blocker Active",
                evidence = video.blocker,
                affectedWork = video.title,
                proposedSolution = "Resolve blocker before next editing/recording session.",
                severity = RiskSeverity.CRITICAL,
                quickTaskTitle = "Unblock: ${video.title.take(40)}",
            )
        }

        // 5. Overdue or un-invoiced sponsor deliverables
        sponsors.forEach { deal ->
            if (deal.paymentStatus == "INVOICED" && deal.invoiceStatus == "OVERDUE") {
                risks += PredictedRisk(
                    id = "overdue_${deal.id}",
                    title = "Overdue Sponsor Invoice",
                    evidence = "${deal.brand} (INR ${deal.amountInr}) marked OVERDUE.",
                    affectedWork = deal.deliverable,
                    proposedSolution = "Draft a polite follow-up reminder (requires owner approval to send).",
                    severity = RiskSeverity.CRITICAL,
                    quickTaskTitle = "Follow up overdue invoice for ${deal.brand}",
                )
            } else if (deal.confirmationStatus == "PENDING_REVIEW") {
                risks += PredictedRisk(
                    id = "review_${deal.id}",
                    title = "Unconfirmed Sponsor Terms",
                    evidence = "${deal.brand}: ${deal.deliverable}",
                    affectedWork = deal.brand,
                    proposedSolution = "Confirm scope, deadline, and draft reply in Studio → Sponsors.",
                    severity = RiskSeverity.WARNING,
                    quickTaskTitle = "",
                )
            }
        }

        // 6. Urgent task congestion warning
        val urgentOpen = tasks.filter { it.priority == "URGENT" && it.status !in listOf("SUCCEEDED", "CANCELLED") }
        if (urgentOpen.size >= 3) {
            risks += PredictedRisk(
                id = "urgent_overload",
                title = "High Urgent Task Load (${urgentOpen.size})",
                evidence = urgentOpen.take(3).joinToString("; ") { it.title },
                affectedWork = "Daily schedule & focus quality",
                proposedSolution = "Re-rank priorities or generate a realistic daily plan.",
                severity = RiskSeverity.WARNING,
                quickTaskTitle = "",
            )
        }

        return risks.sortedBy { it.severity.ordinal }
    }
}
