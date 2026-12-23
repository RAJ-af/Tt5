package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class ItachiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T : Any> observeSubcollection(
        uid: String,
        subcollection: String,
        orderField: String = "createdAt",
        descending: Boolean = true,
        limit: Long = 100L,
    ): Flow<List<T>> = flow {
        val path = "users/$uid/$subcollection"
        emitAll(
            userDoc(uid).collection(subcollection)
                .orderBy(orderField, if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING)
                .limit(limit)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(uid: String): Flow<OwnerProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(OwnerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeTasks(uid: String): Flow<List<ItachiTask>> = observeSubcollection(uid, "tasks")
    fun observeMemories(uid: String): Flow<List<MemoryRecord>> = observeSubcollection(uid, "memories")
    fun observeVideos(uid: String): Flow<List<CreatorVideo>> = observeSubcollection(uid, "videos")
    fun observeSponsors(uid: String): Flow<List<SponsorDeal>> = observeSubcollection(uid, "sponsors")
    fun observeMessages(uid: String): Flow<List<ChatMessage>> =
        observeSubcollection(uid, "messages", orderField = "createdAt", descending = false, limit = 80L)
    fun observeAuditLogs(uid: String): Flow<List<AuditEntry>> =
        observeSubcollection(uid, "auditLogs", limit = 100L)
    fun observePronunciations(uid: String): Flow<List<PronunciationEntry>> =
        observeSubcollection(uid, "pronunciations", limit = 100L)
    fun observeWorkflows(uid: String): Flow<List<WorkflowRecord>> =
        observeSubcollection(uid, "workflows", limit = 60L)
    fun observeOfflineQueue(uid: String): Flow<List<OfflineActionItem>> =
        observeSubcollection(uid, "offlineQueue", limit = 60L)
    fun observeTelemetry(uid: String): Flow<List<TelemetrySample>> =
        observeSubcollection(uid, "telemetrySamples", limit = 120L)
    fun observeConnectorStates(uid: String): Flow<List<ConnectorState>> =
        observeSubcollection(uid, "connectorStates", limit = 20L)

    suspend fun saveInitialProfile(profile: OwnerProfile): Result<Unit> = safeWrite(
        op = OperationType.CREATE,
        path = "users/${auth.currentUser?.uid ?: "unauthenticated"}",
    ) { uid ->
        val ref = userDoc(uid)
        val payload = mapOf<String, Any?>(
            "userId" to uid,
            "displayName" to profile.displayName.take(80).ifBlank { "Creator" },
            "timezone" to profile.timezone.take(80).ifBlank { "UTC" },
            "workStart" to profile.workStart.take(16),
            "personalTime" to profile.personalTime.take(40),
            "workPrepTime" to profile.workPrepTime.take(16),
            "focusReviewTime" to profile.focusReviewTime.take(16),
            "uploadCadenceDays" to profile.uploadCadenceDays.coerceIn(1L, 90L),
            "language" to profile.language,
            "quietHours" to profile.quietHours.take(40),
            "autonomyMode" to profile.autonomyMode,
            "disciplineMode" to profile.disciplineMode,
            "resourceProfile" to profile.resourceProfile,
            "coreTheme" to profile.coreTheme,
            "presenceMode" to profile.presenceMode,
            "voiceEnabled" to profile.voiceEnabled,
            "soundEnabled" to profile.soundEnabled,
            "hapticsEnabled" to profile.hapticsEnabled,
            "reducedMotion" to profile.reducedMotion,
            "darkTheme" to profile.darkTheme,
            "spendingLimitInr" to profile.spendingLimitInr.coerceIn(0L, 1_000_000L),
            "onboardingComplete" to profile.onboardingComplete,
            "totalAiCalls" to 0L,
            "totalFastCalls" to 0L,
            "totalDeepCalls" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        ref.set(payload).await()
    }

    suspend fun updateProfileFields(fields: Map<String, Any>): Result<Unit> = safeWrite(
        op = OperationType.UPDATE,
        path = "users/${auth.currentUser?.uid ?: "unauthenticated"}",
    ) { uid ->
        val safe = fields.toMutableMap()
        safe["updatedAt"] = FieldValue.serverTimestamp()
        userDoc(uid).update(safe).await()
    }

    suspend fun incrementTelemetry(isDeep: Boolean): Result<Unit> = safeWrite(
        op = OperationType.UPDATE,
        path = "users/${auth.currentUser?.uid ?: "unauthenticated"}",
    ) { uid ->
        val updates = mutableMapOf<String, Any>(
            "totalAiCalls" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (isDeep) updates["totalDeepCalls"] = FieldValue.increment(1L)
        else updates["totalFastCalls"] = FieldValue.increment(1L)
        userDoc(uid).update(updates).await()
    }

    suspend fun addTask(
        title: String,
        objective: String = "",
        priority: String = "MEDIUM",
        routingPath: String = "FAST",
        trigger: String = "USER",
        deadlineLabel: String = "",
        requiresApproval: Boolean = false,
        status: String = if (requiresApproval) "WAITING_FOR_APPROVAL" else "QUEUED",
        correlationId: String = newCorrelationId(),
    ): Result<String> = safeWriteValue(OperationType.CREATE, "tasks") { uid ->
        require(title.isNotBlank()) { "Task title cannot be empty" }
        val ref = userDoc(uid).collection("tasks").document()
        val payload = mapOf<String, Any?>(
            "userId" to uid,
            "title" to title.trim().take(160),
            "objective" to objective.trim().take(600),
            "status" to status,
            "priority" to priority,
            "routingPath" to routingPath,
            "trigger" to trigger.take(120),
            "verificationMethod" to "Owner verification",
            "evidence" to "",
            "correlationId" to correlationId.take(80),
            "deadlineLabel" to deadlineLabel.take(80),
            "requiresApproval" to requiresApproval,
            "approvalGranted" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    suspend fun updateTask(taskId: String, updates: Map<String, Any>): Result<Unit> =
        safeWrite(OperationType.UPDATE, "tasks/$taskId") { uid ->
            require(taskId.isNotBlank())
            val safe = updates.toMutableMap()
            safe["updatedAt"] = FieldValue.serverTimestamp()
            userDoc(uid).collection("tasks").document(taskId).update(safe).await()
        }

    suspend fun deleteTask(taskId: String): Result<Unit> =
        safeWrite(OperationType.DELETE, "tasks/$taskId") { uid ->
            userDoc(uid).collection("tasks").document(taskId).delete().await()
        }

    suspend fun addMemory(
        category: String,
        title: String,
        content: String,
        source: String = "Owner input",
        confidence: Double = 1.0,
        confirmationStatus: String = "CONFIRMED",
        linkedEntity: String = "",
        contradictionNote: String = "",
        supersedesId: String = "",
    ): Result<String> = safeWriteValue(OperationType.CREATE, "memories") { uid ->
        require(title.isNotBlank() && content.isNotBlank())
        val ref = userDoc(uid).collection("memories").document()
        val payload = mapOf<String, Any?>(
            "userId" to uid,
            "category" to category,
            "title" to title.trim().take(160),
            "content" to content.trim().take(2000),
            "source" to source.trim().take(160),
            "confidence" to confidence.coerceIn(0.0, 1.0),
            "confirmationStatus" to confirmationStatus,
            "linkedEntity" to linkedEntity.trim().take(120),
            "contradictionNote" to contradictionNote.trim().take(400),
            "supersedesId" to supersedesId.trim().take(128),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
        ref.set(payload).await()
        ref.id
    }

    suspend fun supersedeMemory(
        oldMemoryId: String,
        category: String,
        newTitle: String,
        newContent: String,
        linkedEntity: String,
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "memories/$oldMemoryId") { uid ->
        userDoc(uid).collection("memories").document(oldMemoryId).update(
            mapOf(
                "confirmationStatus" to "SUPERSEDED",
                "contradictionNote" to "Corrected and replaced by a newer record.",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        val newRef = userDoc(uid).collection("memories").document()
        newRef.set(
            mapOf(
                "userId" to uid,
                "category" to category,
                "title" to newTitle.trim().take(160),
                "content" to newContent.trim().take(2000),
                "source" to "Owner correction",
                "confidence" to 1.0,
                "confirmationStatus" to "CONFIRMED",
                "linkedEntity" to linkedEntity.trim().take(120),
                "contradictionNote" to "",
                "supersedesId" to oldMemoryId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> =
        safeWrite(OperationType.DELETE, "memories/$memoryId") { uid ->
            userDoc(uid).collection("memories").document(memoryId).delete().await()
        }

    suspend fun addVideo(
        title: String,
        stage: String = "IDEA",
        sponsorName: String = "",
        targetDate: String = "",
        effortEstHours: Double = 6.0,
        blocker: String = "",
        notes: String = "",
    ): Result<String> = safeWriteValue(OperationType.CREATE, "videos") { uid ->
        require(title.isNotBlank())
        val ref = userDoc(uid).collection("videos").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "title" to title.trim().take(160),
                "stage" to stage,
                "sponsorName" to sponsorName.trim().take(120),
                "targetDate" to targetDate.trim().take(60),
                "effortEstHours" to effortEstHours.coerceIn(0.0, 500.0),
                "effortActualHours" to 0.0,
                "blocker" to blocker.trim().take(300),
                "notes" to notes.trim().take(1500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        ref.id
    }

    suspend fun updateVideo(videoId: String, updates: Map<String, Any>): Result<Unit> =
        safeWrite(OperationType.UPDATE, "videos/$videoId") { uid ->
            val safe = updates.toMutableMap()
            safe["updatedAt"] = FieldValue.serverTimestamp()
            userDoc(uid).collection("videos").document(videoId).update(safe).await()
        }

    suspend fun deleteVideo(videoId: String): Result<Unit> =
        safeWrite(OperationType.DELETE, "videos/$videoId") { uid ->
            userDoc(uid).collection("videos").document(videoId).delete().await()
        }

    suspend fun addSponsor(
        brand: String,
        deliverable: String,
        deadline: String = "",
        amountInr: Long = 0L,
        invoiceStatus: String = "NOT_SENT",
        paymentStatus: String = "EXPECTED",
        confirmationStatus: String = "PENDING_REVIEW",
        contactNote: String = "",
        draftReply: String = "",
    ): Result<String> = safeWriteValue(OperationType.CREATE, "sponsors") { uid ->
        require(brand.isNotBlank() && deliverable.isNotBlank())
        val ref = userDoc(uid).collection("sponsors").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "brand" to brand.trim().take(120),
                "deliverable" to deliverable.trim().take(400),
                "deadline" to deadline.trim().take(60),
                "amountInr" to amountInr.coerceIn(0L, 100_000_000L),
                "invoiceStatus" to invoiceStatus,
                "paymentStatus" to paymentStatus,
                "confirmationStatus" to confirmationStatus,
                "contactNote" to contactNote.trim().take(1200),
                "draftReply" to draftReply.trim().take(2000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        ref.id
    }

    suspend fun updateSponsor(sponsorId: String, updates: Map<String, Any>): Result<Unit> =
        safeWrite(OperationType.UPDATE, "sponsors/$sponsorId") { uid ->
            val safe = updates.toMutableMap()
            safe["updatedAt"] = FieldValue.serverTimestamp()
            userDoc(uid).collection("sponsors").document(sponsorId).update(safe).await()
        }

    suspend fun deleteSponsor(sponsorId: String): Result<Unit> =
        safeWrite(OperationType.DELETE, "sponsors/$sponsorId") { uid ->
            userDoc(uid).collection("sponsors").document(sponsorId).delete().await()
        }

    suspend fun addMessage(
        role: String,
        text: String,
        routingPath: String,
        modelName: String = "",
        latencyMs: Long = 0L,
        cardType: String = "",
        cardTitle: String = "",
        cardSubtitle: String = "",
        cardItems: List<String> = emptyList(),
    ): Result<Unit> = safeWrite(OperationType.CREATE, "messages") { uid ->
        val safeText = text.trim().take(6000)
        if (safeText.isEmpty()) return@safeWrite
        val ref = userDoc(uid).collection("messages").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "role" to role,
                "text" to safeText,
                "routingPath" to routingPath,
                "modelName" to modelName.take(80),
                "latencyMs" to latencyMs.coerceIn(0L, 300_000L),
                "cardType" to cardType.take(40),
                "cardTitle" to cardTitle.take(160),
                "cardSubtitle" to cardSubtitle.take(240),
                "cardItems" to cardItems.take(12).map { it.take(260) },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun logAudit(
        trigger: String,
        objective: String,
        permissionDecision: String,
        operation: String,
        target: String = "",
        result: String,
        verificationEvidence: String = "",
        correlationId: String = newCorrelationId(),
    ): Result<Unit> = safeWrite(OperationType.CREATE, "auditLogs") { uid ->
        val ref = userDoc(uid).collection("auditLogs").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "trigger" to trigger.take(120).ifBlank { "SYSTEM" },
                "objective" to objective.take(400).ifBlank { operation },
                "permissionDecision" to permissionDecision,
                "operation" to operation.take(120).ifBlank { "OP" },
                "target" to target.take(200),
                "result" to result.take(400).ifBlank { "Recorded" },
                "verificationEvidence" to verificationEvidence.take(600),
                "correlationId" to correlationId.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun addPronunciation(
        term: String,
        spokenAs: String,
        category: String = "Tech",
        language: String = "en-IN",
    ): Result<Unit> = safeWrite(OperationType.CREATE, "pronunciations") { uid ->
        require(term.isNotBlank() && spokenAs.isNotBlank())
        val ref = userDoc(uid).collection("pronunciations").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "term" to term.trim().take(80),
                "spokenAs" to spokenAs.trim().take(120),
                "category" to category.trim().take(60),
                "language" to language.trim().take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun deletePronunciation(entryId: String): Result<Unit> =
        safeWrite(OperationType.DELETE, "pronunciations/$entryId") { uid ->
            userDoc(uid).collection("pronunciations").document(entryId).delete().await()
        }

    suspend fun addWorkflow(
        name: String,
        objective: String,
        preconditions: String,
        steps: List<String>,
        verification: String,
    ): Result<Unit> = safeWrite(OperationType.CREATE, "workflows") { uid ->
        require(name.isNotBlank() && objective.isNotBlank())
        val ref = userDoc(uid).collection("workflows").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "name" to name.trim().take(120),
                "version" to 1L,
                "objective" to objective.trim().take(400),
                "preconditions" to preconditions.trim().take(300),
                "steps" to steps.filter { it.isNotBlank() }.take(20).map { it.trim().take(240) },
                "verification" to verification.trim().take(300),
                "tested" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun deleteWorkflow(workflowId: String): Result<Unit> =
        safeWrite(OperationType.DELETE, "workflows/$workflowId") { uid ->
            userDoc(uid).collection("workflows").document(workflowId).delete().await()
        }

    suspend fun enqueueOfflineAction(
        actionType: String,
        payload: String,
        idempotencyKey: String = "oq-" + UUID.randomUUID().toString().take(12),
    ): Result<String> = safeWriteValue(OperationType.CREATE, "offlineQueue") { uid ->
        val ref = userDoc(uid).collection("offlineQueue").document(idempotencyKey)
        ref.set(
            mapOf(
                "userId" to uid,
                "idempotencyKey" to idempotencyKey.take(80),
                "actionType" to actionType.take(60).ifBlank { "TASK_NOTE" },
                "payload" to payload.trim().take(1200),
                "status" to "QUEUED",
                "retryCount" to 0L,
                "lastError" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        ref.id
    }

    suspend fun updateOfflineAction(itemId: String, status: String, retryCount: Long, lastError: String = ""): Result<Unit> =
        safeWrite(OperationType.UPDATE, "offlineQueue/$itemId") { uid ->
            userDoc(uid).collection("offlineQueue").document(itemId).update(
                mapOf(
                    "status" to status,
                    "retryCount" to retryCount.coerceIn(0L, 20L),
                    "lastError" to lastError.take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }

    suspend fun deleteOfflineAction(itemId: String): Result<Unit> =
        safeWrite(OperationType.DELETE, "offlineQueue/$itemId") { uid ->
            userDoc(uid).collection("offlineQueue").document(itemId).delete().await()
        }

    suspend fun recordTelemetry(
        stage: String,
        modelName: String,
        latencyMs: Long,
        outcome: String,
    ): Result<Unit> = safeWrite(OperationType.CREATE, "telemetrySamples") { uid ->
        val validStage = if (stage in listOf("FAST", "DEEP", "VISION", "PLAN", "VOICE", "CONTROL", "NEXUS")) stage else "FAST"
        val validOutcome = if (outcome in listOf("OK", "FALLBACK", "ERROR", "CANCELLED")) outcome else "OK"
        val ref = userDoc(uid).collection("telemetrySamples").document()
        ref.set(
            mapOf(
                "userId" to uid,
                "stage" to validStage,
                "modelName" to modelName.take(80),
                "latencyMs" to latencyMs.coerceIn(0L, 300_000L),
                "outcome" to validOutcome,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun upsertConnectorState(
        connectorId: String,
        authStatus: String,
        lastSummary: String,
        errorKind: String,
        items: List<String>,
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "connectorStates/$connectorId") { uid ->
        val ref = userDoc(uid).collection("connectorStates").document(connectorId)
        val snap = ref.get().await()
        val safeStatus = if (authStatus in listOf("CONNECTED", "UNAUTHENTICATED", "DENIED", "QUOTA", "TRANSIENT", "UNAVAILABLE")) authStatus else "UNAVAILABLE"
        if (snap.exists()) {
            ref.update(
                mapOf(
                    "connectorId" to connectorId.take(40),
                    "authStatus" to safeStatus,
                    "lastSummary" to lastSummary.take(400),
                    "errorKind" to errorKind.take(40),
                    "items" to items.take(12).map { it.take(240) },
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "connectorId" to connectorId.take(40),
                    "authStatus" to safeStatus,
                    "lastSummary" to lastSummary.take(400),
                    "errorKind" to errorKind.take(40),
                    "items" to items.take(12).map { it.take(240) },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun clearMessages(): Result<Unit> = safeWrite(OperationType.DELETE, "messages") { uid ->
        val snap = userDoc(uid).collection("messages").limit(100).get().await()
        for (doc in snap.documents) {
            doc.reference.delete().await()
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> = safeWrite(OperationType.DELETE, "users/*") { uid ->
        val collections = listOf(
            "tasks", "memories", "videos", "sponsors",
            "messages", "auditLogs", "pronunciations", "workflows",
            "offlineQueue", "telemetrySamples", "connectorStates",
        )
        for (col in collections) {
            val snap = userDoc(uid).collection(col).limit(200).get().await()
            for (doc in snap.documents) {
                doc.reference.delete().await()
            }
        }
        userDoc(uid).delete().await()
    }

    fun exportAllAsJson(
        profile: OwnerProfile?,
        tasks: List<ItachiTask>,
        memories: List<MemoryRecord>,
        videos: List<CreatorVideo>,
        sponsors: List<SponsorDeal>,
        workflows: List<WorkflowRecord>,
        pronunciations: List<PronunciationEntry>,
    ): String {
        val root = JSONObject()
        root.put("exportedAtMs", System.currentTimeMillis())
        root.put("system", "Project Itachi Android")
        if (profile != null) {
            root.put(
                "profile",
                JSONObject()
                    .put("displayName", profile.displayName)
                    .put("timezone", profile.timezone)
                    .put("workStart", profile.workStart)
                    .put("personalTime", profile.personalTime)
                    .put("uploadCadenceDays", profile.uploadCadenceDays)
                    .put("autonomyMode", profile.autonomyMode)
                    .put("disciplineMode", profile.disciplineMode)
                    .put("resourceProfile", profile.resourceProfile)
                    .put("coreTheme", profile.coreTheme)
            )
        }
        root.put("tasks", JSONArray(tasks.map {
            JSONObject().put("id", it.id).put("title", it.title).put("status", it.status)
                .put("priority", it.priority).put("routingPath", it.routingPath).put("evidence", it.evidence)
        }))
        root.put("memories", JSONArray(memories.map {
            JSONObject().put("id", it.id).put("category", it.category).put("title", it.title)
                .put("content", it.content).put("confirmationStatus", it.confirmationStatus).put("source", it.source)
        }))
        root.put("videos", JSONArray(videos.map {
            JSONObject().put("id", it.id).put("title", it.title).put("stage", it.stage)
                .put("sponsorName", it.sponsorName).put("targetDate", it.targetDate)
        }))
        root.put("sponsors", JSONArray(sponsors.map {
            JSONObject().put("id", it.id).put("brand", it.brand).put("deliverable", it.deliverable)
                .put("amountInr", it.amountInr).put("invoiceStatus", it.invoiceStatus)
                .put("paymentStatus", it.paymentStatus)
        }))
        root.put("workflows", JSONArray(workflows.map {
            JSONObject().put("id", it.id).put("name", it.name).put("version", it.version)
                .put("objective", it.objective).put("steps", JSONArray(it.steps))
        }))
        root.put("pronunciations", JSONArray(pronunciations.map {
            JSONObject().put("term", it.term).put("spokenAs", it.spokenAs)
        }))
        return root.toString(2)
    }

    private suspend fun safeWrite(
        op: OperationType,
        path: String,
        block: suspend (uid: String) -> Unit,
    ): Result<Unit> = safeWriteValue(op, path) { uid ->
        block(uid)
        Unit
    }

    private suspend fun <T> safeWriteValue(
        op: OperationType,
        path: String,
        block: suspend (uid: String) -> T,
    ): Result<T> = try {
        val uid = requireUserId()
        Result.success(block(uid))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, "users/${auth.currentUser?.uid ?: "unauthenticated"}/$path")
        Result.failure(e)
    }

    companion object {
        fun newCorrelationId(): String = "itc-" + UUID.randomUUID().toString().take(8)
    }
}
