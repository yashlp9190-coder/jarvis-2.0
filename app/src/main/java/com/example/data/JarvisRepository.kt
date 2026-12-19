package com.example.data

import android.content.Context
import com.example.R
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

class JarvisRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access cloud data.")
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("Account changed; aborting cross-user operation.")
        }
        return uid
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    // --- Memories ---
    fun observeMemories(uid: String): Flow<List<MemoryItem>> = flow {
        val path = "users/$uid/memories"
        emitAll(
            userRoot(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MemoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addMemory(
        title: String,
        content: String,
        category: String,
        topic: String,
        importance: Int,
        sourceRef: String,
        expirationLabel: String,
    ): Result<String> {
        var path = "users/unauthenticated/memories"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanContent = content.trim().take(4000)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty." }
            require(cleanContent.isNotEmpty()) { "Content cannot be empty." }
            val validCategory = MemoryCategory.entries.firstOrNull { it.label == category }?.label
                ?: MemoryCategory.Personal.label
            val validExpiration = ExpirationOption.entries.firstOrNull { it.label == expirationLabel }?.label
                ?: ExpirationOption.Never.label
            val clampedImportance = importance.coerceIn(1, 5)
            val docRef = userRoot(uid).collection("memories").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "content" to cleanContent,
                "category" to validCategory,
                "topic" to topic.trim().take(60),
                "importance" to clampedImportance,
                "sourceRef" to sourceRef.trim().take(160),
                "expirationLabel" to validExpiration,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        memoryId: String,
        title: String,
        content: String,
        category: String,
        topic: String,
        importance: Int,
        sourceRef: String,
        expirationLabel: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/memories/$memoryId"
        return try {
            val uid = requireUserId()
            require(memoryId.isNotBlank()) { "Memory ID is required." }
            val cleanTitle = title.trim().take(120)
            val cleanContent = content.trim().take(4000)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty." }
            require(cleanContent.isNotEmpty()) { "Content cannot be empty." }
            val docRef = userRoot(uid).collection("memories").document(memoryId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "category" to (MemoryCategory.entries.firstOrNull { it.label == category }?.label ?: MemoryCategory.Personal.label),
                    "topic" to topic.trim().take(60),
                    "importance" to importance.coerceIn(1, 5),
                    "sourceRef" to sourceRef.trim().take(160),
                    "expirationLabel" to (ExpirationOption.entries.firstOrNull { it.label == expirationLabel }?.label ?: ExpirationOption.Never.label),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var path = "users/unauthenticated/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("memories").document(memoryId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Workflows ---
    fun observeWorkflows(uid: String): Flow<List<WorkflowItem>> = flow {
        val path = "users/$uid/workflows"
        emitAll(
            userRoot(uid).collection("workflows")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(WorkflowItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addWorkflow(
        name: String,
        description: String,
        trigger: String,
        steps: List<String>,
        status: WorkflowStatus = WorkflowStatus.DRAFT,
        requiresApproval: Boolean = true,
        retryLimit: Int = 1,
    ): Result<String> {
        var path = "users/unauthenticated/workflows"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            val cleanTrigger = trigger.trim().take(120)
            val cleanSteps = steps.map { it.trim().take(180) }.filter { it.isNotEmpty() }.take(12)
            require(cleanName.isNotEmpty()) { "Workflow name cannot be empty." }
            require(cleanTrigger.isNotEmpty()) { "Trigger cannot be empty." }
            val docRef = userRoot(uid).collection("workflows").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "description" to description.trim().take(500),
                "trigger" to cleanTrigger,
                "steps" to cleanSteps,
                "status" to status.name,
                "requiresApproval" to requiresApproval,
                "retryLimit" to retryLimit.coerceIn(0, 5),
                "runCount" to 0,
                "lastRunResult" to "Not run yet",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkflowStatus(
        workflowId: String,
        status: WorkflowStatus,
    ): Result<Unit> {
        var path = "users/unauthenticated/workflows/$workflowId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("workflows").document(workflowId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordWorkflowRun(
        workflowId: String,
        newRunCount: Int,
        resultSummary: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/workflows/$workflowId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("workflows").document(workflowId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "runCount" to newRunCount.coerceIn(0, 100000),
                    "lastRunResult" to resultSummary.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkflow(workflowId: String): Result<Unit> {
        var path = "users/unauthenticated/workflows/$workflowId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("workflows").document(workflowId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Feature Overrides (400-Capability Master Registry) ---
    fun observeFeatureOverrides(uid: String): Flow<List<FeatureOverride>> = flow {
        val path = "users/$uid/featureOverrides"
        emitAll(
            userRoot(uid).collection("featureOverrides")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FeatureOverride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertFeatureOverride(
        featureId: String,
        implementationStatus: ImplementationStatus,
        testingStatus: TestingStatus,
        notes: String,
        existsAlready: Boolean,
    ): Result<Unit> {
        var path = "users/unauthenticated/featureOverrides/$featureId"
        return try {
            val uid = requireUserId()
            val cleanId = featureId.trim().take(20)
            require(cleanId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) { "Invalid feature ID." }
            val docRef = userRoot(uid).collection("featureOverrides").document(cleanId)
            path = docRef.path
            if (existsAlready) {
                docRef.update(
                    mapOf(
                        "implementationStatus" to implementationStatus.name,
                        "testingStatus" to testingStatus.name,
                        "notes" to notes.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "featureId" to cleanId,
                        "implementationStatus" to implementationStatus.name,
                        "testingStatus" to testingStatus.name,
                        "notes" to notes.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Voice Commands Dictionary ---
    fun observeVoiceCommands(uid: String): Flow<List<VoiceCommandItem>> = flow {
        val path = "users/$uid/voiceCommands"
        emitAll(
            userRoot(uid).collection("voiceCommands")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VoiceCommandItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addVoiceCommand(
        phrase: String,
        action: String,
        category: VoiceCommandCategory,
    ): Result<Unit> {
        var path = "users/unauthenticated/voiceCommands"
        return try {
            val uid = requireUserId()
            val cleanPhrase = phrase.trim().take(120)
            val cleanAction = action.trim().take(200)
            require(cleanPhrase.isNotEmpty() && cleanAction.isNotEmpty()) { "Phrase and action are required." }
            val docRef = userRoot(uid).collection("voiceCommands").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "phrase" to cleanPhrase,
                    "action" to cleanAction,
                    "category" to category.name,
                    "usageCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementVoiceCommandUsage(commandId: String, currentCount: Long): Result<Unit> {
        var path = "users/unauthenticated/voiceCommands/$commandId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("voiceCommands").document(commandId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "usageCount" to (currentCount + 1L).coerceAtMost(100000L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVoiceCommand(commandId: String): Result<Unit> {
        var path = "users/unauthenticated/voiceCommands/$commandId"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("voiceCommands").document(commandId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Audit Logs ---
    fun observeAuditLogs(uid: String): Flow<List<AuditLogItem>> = flow {
        val path = "users/$uid/auditLogs"
        emitAll(
            userRoot(uid).collection("auditLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AuditLogItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun logAuditEvent(
        eventType: String,
        summary: String,
        severity: AuditSeverity = AuditSeverity.INFO,
    ): Result<Unit> {
        var path = "users/unauthenticated/auditLogs"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("auditLogs").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "eventType" to eventType.trim().take(60),
                    "summary" to summary.trim().take(300),
                    "severity" to severity.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
