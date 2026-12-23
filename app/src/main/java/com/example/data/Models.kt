package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class OwnerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Creator",
    val timezone: String = "UTC",
    val workStart: String = "15:00",
    val personalTime: String = "13:00-15:00",
    val workPrepTime: String = "14:50",
    val focusReviewTime: String = "15:10",
    val uploadCadenceDays: Long = 7L,
    val language: String = "HINGLISH",
    val quietHours: String = "23:00-08:00",
    val autonomyMode: String = "BALANCED",
    val disciplineMode: String = "CONTEXTUAL",
    val resourceProfile: String = "BALANCED",
    val coreTheme: String = "ORIGINAL",
    val presenceMode: String = "NORMAL",
    val voiceEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val darkTheme: Boolean = true,
    val spendingLimitInr: Long = 0L,
    val onboardingComplete: Boolean = false,
    val totalAiCalls: Long = 0L,
    val totalFastCalls: Long = 0L,
    val totalDeepCalls: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ItachiTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val objective: String = "",
    val status: String = "QUEUED",
    val priority: String = "MEDIUM",
    val routingPath: String = "FAST",
    val trigger: String = "USER",
    val verificationMethod: String = "Owner verification",
    val evidence: String = "",
    val correlationId: String = "",
    val deadlineLabel: String = "",
    val requiresApproval: Boolean = false,
    val approvalGranted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MemoryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "DECISION",
    val title: String = "",
    val content: String = "",
    val source: String = "Owner input",
    val confidence: Double = 1.0,
    val confirmationStatus: String = "CONFIRMED",
    val linkedEntity: String = "",
    val contradictionNote: String = "",
    val supersedesId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CreatorVideo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val stage: String = "IDEA",
    val sponsorName: String = "",
    val targetDate: String = "",
    val effortEstHours: Double = 6.0,
    val effortActualHours: Double = 0.0,
    val blocker: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SponsorDeal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brand: String = "",
    val deliverable: String = "",
    val deadline: String = "",
    val amountInr: Long = 0L,
    val invoiceStatus: String = "NOT_SENT",
    val paymentStatus: String = "EXPECTED",
    val confirmationStatus: String = "PENDING_REVIEW",
    val contactNote: String = "",
    val draftReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val text: String = "",
    val routingPath: String = "FAST",
    val modelName: String = "",
    val latencyMs: Long = 0L,
    val cardType: String = "",
    val cardTitle: String = "",
    val cardSubtitle: String = "",
    val cardItems: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trigger: String = "",
    val objective: String = "",
    val permissionDecision: String = "ALLOWED",
    val operation: String = "",
    val target: String = "",
    val result: String = "",
    val verificationEvidence: String = "",
    val correlationId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PronunciationEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val term: String = "",
    val spokenAs: String = "",
    val category: String = "Tech",
    val language: String = "en-IN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WorkflowRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val version: Long = 1L,
    val objective: String = "",
    val preconditions: String = "",
    val steps: List<String> = emptyList(),
    val verification: String = "",
    val tested: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class OfflineActionItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val idempotencyKey: String = "",
    val actionType: String = "TASK_NOTE",
    val payload: String = "",
    val status: String = "QUEUED",
    val retryCount: Long = 0L,
    val lastError: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TelemetrySample(
    @DocumentId val id: String = "",
    val userId: String = "",
    val stage: String = "FAST",
    val modelName: String = "",
    val latencyMs: Long = 0L,
    val outcome: String = "OK",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ConnectorState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val connectorId: String = "",
    val authStatus: String = "UNAUTHENTICATED",
    val lastSummary: String = "",
    val errorKind: String = "NONE",
    val items: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

