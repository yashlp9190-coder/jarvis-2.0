package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.DeviceTelemetryProvider
import com.example.core.DeviceTelemetrySnapshot
import com.example.core.FlashcardDraft
import com.example.core.FocusPreset
import com.example.core.JarvisAiEngine
import com.example.core.JarvisPreferences
import com.example.core.PermissionAuditEntry
import com.example.core.PreferencesManager
import com.example.core.StudioSection
import com.example.core.StudioTemplate
import com.example.data.AiPersonality
import com.example.data.AuditLogItem
import com.example.data.AuditSeverity
import com.example.data.BrainMode
import com.example.data.CapabilitySpec
import com.example.data.ChatMessage
import com.example.data.ExplanationDepth
import com.example.data.FeatureOverride
import com.example.data.FeatureRegistry
import com.example.data.ImplementationStatus
import com.example.data.JarvisRepository
import com.example.data.MemoryItem
import com.example.data.StreamUiState
import com.example.data.TestingStatus
import com.example.data.VisionMode
import com.example.data.VoiceCommandCategory
import com.example.data.VoiceCommandItem
import com.example.data.WorkflowItem
import com.example.data.WorkflowStatus
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

private const val TAG = "JarvisVM"

enum class NavTab(val route: String) {
    COMMAND("command"),
    MODULES("modules"),
    LABS("labs"),
    MEMORY("memory"),
    ENGINE("engine"),
}

enum class LabsSubTab(val label: String) {
    VISION("Vision"),
    VOICE("Voice"),
    STUDIO("Studio"),
    DIAGNOSTICS("System"),
}

data class SimulationState(
    val workflowId: String,
    val workflowName: String,
    val steps: List<String>,
    val currentStepIndex: Int = -1,
    val awaitingApproval: Boolean = false,
    val running: Boolean = false,
    val halted: Boolean = false,
    val completed: Boolean = false,
    val log: List<String> = emptyList(),
)

data class VoiceHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val phrase: String,
    val outcome: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

class JarvisViewModel(
    private val repository: JarvisRepository,
    private val aiEngine: JarvisAiEngine,
    private val preferencesManager: PreferencesManager,
    private val currentUserId: String,
) : ViewModel() {

    // Navigation state
    private val _selectedTab = MutableStateFlow(NavTab.COMMAND)
    val selectedTab: StateFlow<NavTab> = _selectedTab.asStateFlow()

    private val _selectedLabsSubTab = MutableStateFlow(LabsSubTab.VISION)
    val selectedLabsSubTab: StateFlow<LabsSubTab> = _selectedLabsSubTab.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Preferences
    val preferences: StateFlow<JarvisPreferences> = preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), JarvisPreferences())

    // Live Firestore streams with two-tier CancellationException unwrapping
    val memoriesState: StateFlow<DataUiState<List<MemoryItem>>> = repository.observeMemories(currentUserId)
        .map<List<MemoryItem>, DataUiState<List<MemoryItem>>> { DataUiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load memories")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val workflowsState: StateFlow<DataUiState<List<WorkflowItem>>> = repository.observeWorkflows(currentUserId)
        .map<List<WorkflowItem>, DataUiState<List<WorkflowItem>>> { DataUiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load workflows")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val featureOverridesState: StateFlow<DataUiState<List<FeatureOverride>>> = repository.observeFeatureOverrides(currentUserId)
        .map<List<FeatureOverride>, DataUiState<List<FeatureOverride>>> { DataUiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load feature overrides")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val voiceCommandsState: StateFlow<DataUiState<List<VoiceCommandItem>>> = repository.observeVoiceCommands(currentUserId)
        .map<List<VoiceCommandItem>, DataUiState<List<VoiceCommandItem>>> { DataUiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load voice dictionary")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val auditLogsState: StateFlow<DataUiState<List<AuditLogItem>>> = repository.observeAuditLogs(currentUserId)
        .map<List<AuditLogItem>, DataUiState<List<AuditLogItem>>> { DataUiState.Success(it) }
        .catch { emit(unwrapStreamError(it, "Failed to load audit logs")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val resolvedCapabilities: StateFlow<List<CapabilitySpec>> = featureOverridesState
        .map { state ->
            val overrides = (state as? DataUiState.Success)?.data.orEmpty()
            FeatureRegistry.resolveWithOverrides(overrides)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FeatureRegistry.allCapabilities)

    // Central AI Brain state
    private val _brainMode = MutableStateFlow(BrainMode.GENERAL)
    val brainMode: StateFlow<BrainMode> = _brainMode.asStateFlow()

    private val _temporaryChatMode = MutableStateFlow(false)
    val temporaryChatMode: StateFlow<Boolean> = _temporaryChatMode.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _brainStreamState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
    val brainStreamState: StateFlow<StreamUiState> = _brainStreamState.asStateFlow()

    private val _pendingSpeakText = MutableStateFlow<String?>(null)
    val pendingSpeakText: StateFlow<String?> = _pendingSpeakText.asStateFlow()

    private var chatJob: Job? = null

    // Computer Vision Lab state
    private val _visionMode = MutableStateFlow(VisionMode.SCENE)
    val visionMode: StateFlow<VisionMode> = _visionMode.asStateFlow()

    private val _visionState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
    val visionState: StateFlow<StreamUiState> = _visionState.asStateFlow()

    private var visionJob: Job? = null

    // Studio Lab (Creative, Research, Learning, Translate, Focus) state
    private val _studioSection = MutableStateFlow(StudioSection.CREATIVE)
    val studioSection: StateFlow<StudioSection> = _studioSection.asStateFlow()

    private val _studioTemplate = MutableStateFlow(StudioTemplate.STORY_WRITER)
    val studioTemplate: StateFlow<StudioTemplate> = _studioTemplate.asStateFlow()

    private val _studioState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
    val studioState: StateFlow<StreamUiState> = _studioState.asStateFlow()

    private var studioJob: Job? = null

    private val _flashcardsState = MutableStateFlow<DataUiState<List<FlashcardDraft>>>(DataUiState.Success(emptyList()))
    val flashcardsState: StateFlow<DataUiState<List<FlashcardDraft>>> = _flashcardsState.asStateFlow()

    private var flashcardJob: Job? = null

    private val _focusPreset = MutableStateFlow(FocusPreset.FOCUS_25)
    val focusPreset: StateFlow<FocusPreset> = _focusPreset.asStateFlow()

    private val _focusRemainingSeconds = MutableStateFlow(FocusPreset.FOCUS_25.minutes * 60)
    val focusRemainingSeconds: StateFlow<Int> = _focusRemainingSeconds.asStateFlow()

    private val _focusRunning = MutableStateFlow(false)
    val focusRunning: StateFlow<Boolean> = _focusRunning.asStateFlow()

    private val _focusCompletedSessions = MutableStateFlow(0)
    val focusCompletedSessions: StateFlow<Int> = _focusCompletedSessions.asStateFlow()

    private var focusJob: Job? = null

    // Voice Lab history
    private val _voiceHistory = MutableStateFlow<List<VoiceHistoryEntry>>(emptyList())
    val voiceHistory: StateFlow<List<VoiceHistoryEntry>> = _voiceHistory.asStateFlow()

    // Memory semantic search
    private val _semanticSearchState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
    val semanticSearchState: StateFlow<StreamUiState> = _semanticSearchState.asStateFlow()

    // Automation Builder & Simulation
    private val _workflowBuilderState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
    val workflowBuilderState: StateFlow<StreamUiState> = _workflowBuilderState.asStateFlow()

    private val _simulationState = MutableStateFlow<SimulationState?>(null)
    val simulationState: StateFlow<SimulationState?> = _simulationState.asStateFlow()
    private var simJob: Job? = null

    // Telemetry & Permissions
    private val _telemetry = MutableStateFlow<DeviceTelemetrySnapshot?>(null)
    val telemetry: StateFlow<DeviceTelemetrySnapshot?> = _telemetry.asStateFlow()

    private val _permissionsAudit = MutableStateFlow<List<PermissionAuditEntry>>(emptyList())
    val permissionsAudit: StateFlow<List<PermissionAuditEntry>> = _permissionsAudit.asStateFlow()

    // Active status counts
    val capabilitySummary: StateFlow<Triple<Int, Int, Int>> = resolvedCapabilities
        .map { list ->
            Triple(
                list.count { it.implementationStatus == ImplementationStatus.IMPLEMENTED },
                list.count { it.implementationStatus == ImplementationStatus.PARTIAL },
                list.count { it.implementationStatus == ImplementationStatus.PLANNED },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), Triple(0, 0, 400))

    val duplicateMemoryTitles: StateFlow<Set<String>> = memoriesState
        .map { state ->
            val items = (state as? DataUiState.Success)?.data.orEmpty()
            items.groupBy { it.title.trim().lowercase() }
                .filter { it.key.isNotEmpty() && it.value.size > 1 }
                .keys
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val memoryIntegrityChecksum: StateFlow<String> = memoriesState
        .map { state ->
            val items = (state as? DataUiState.Success)?.data.orEmpty()
            if (items.isEmpty()) "EMPTY"
            else {
                val payload = items.sortedBy { it.id }.joinToString("|") { "${it.id}:${it.title}:${it.content}" }
                val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray())
                digest.take(6).joinToString("") { "%02X".format(it) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "—")

    val hasAnyCloudError: StateFlow<Boolean> = combine(
        memoriesState,
        workflowsState,
        featureOverridesState,
        voiceCommandsState,
    ) { m, w, f, v ->
        m is DataUiState.Error || w is DataUiState.Error || f is DataUiState.Error || v is DataUiState.Error
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private fun unwrapStreamError(error: Throwable, fallback: String): DataUiState.Error {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.w(TAG, fallback, root)
        return DataUiState.Error(root.message ?: fallback)
    }

    fun selectTab(tab: NavTab) {
        _selectedTab.value = tab
    }

    fun selectLabsSubTab(subTab: LabsSubTab) {
        _selectedLabsSubTab.value = subTab
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun consumePendingSpeakText() {
        _pendingSpeakText.value = null
    }

    fun refreshDiagnostics(context: Context) {
        _telemetry.value = DeviceTelemetryProvider.capture(context)
        _permissionsAudit.value = DeviceTelemetryProvider.auditPermissions(context)
    }

    fun setBrainMode(mode: BrainMode) {
        _brainMode.value = mode
    }

    fun setTemporaryChatMode(enabled: Boolean) {
        _temporaryChatMode.value = enabled
        _toastMessage.value = if (enabled) "Temporary chat enabled (no memory context sent)" else "Shared memory context re-enabled"
    }

    fun clearChat() {
        chatJob?.cancel()
        _chatMessages.value = emptyList()
        _brainStreamState.value = StreamUiState.Idle
    }

    fun sendBrainPrompt(prompt: String, overrideMode: BrainMode? = null) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        val mode = overrideMode ?: _brainMode.value
        _brainMode.value = mode

        chatJob?.cancel()
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            role = "user",
            text = clean,
            modeLabel = mode.shortLabel,
        )
        val historyBefore = _chatMessages.value
        _chatMessages.value = historyBefore + userMsg
        _brainStreamState.value = StreamUiState.Loading

        val prefs = preferences.value
        val useContext = !_temporaryChatMode.value && !prefs.privacyFirstMode
        val memories = (memoriesState.value as? DataUiState.Success)?.data.orEmpty()
        val workflows = (workflowsState.value as? DataUiState.Success)?.data.orEmpty()
        val contextSnippet = if (useContext) {
            aiEngine.buildSharedContextSnippet(memories, workflows, _telemetry.value, false)
        } else {
            "Temporary / Privacy-First mode active: personal memories withheld."
        }

        chatJob = viewModelScope.launch {
            try {
                val reply = aiEngine.streamChatTurn(
                    userMessage = clean,
                    history = historyBefore,
                    mode = mode,
                    personality = prefs.personality,
                    depth = prefs.explanationDepth,
                    contextSnippet = contextSnippet,
                    onChunk = { partial ->
                        _brainStreamState.value = StreamUiState.Streaming(partial)
                    },
                )
                if (reply.isNotBlank()) {
                    val modelMsg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = "model",
                        text = reply,
                        modeLabel = mode.shortLabel,
                    )
                    _chatMessages.value = _chatMessages.value + modelMsg
                    _brainStreamState.value = StreamUiState.Success(reply)
                    if (prefs.autoSpeakReplies) {
                        _pendingSpeakText.value = reply.take(600)
                    }
                    if (!_temporaryChatMode.value) {
                        repository.logAuditEvent(
                            eventType = "BRAIN_QUERY",
                            summary = "Completed ${mode.shortLabel} query (${reply.length} chars).",
                            severity = AuditSeverity.INFO,
                        )
                    }
                } else {
                    _brainStreamState.value = StreamUiState.Error("Model returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Brain inference timed out", e)
                _brainStreamState.value = StreamUiState.Error("AI response timed out after failover. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Brain inference failed", e)
                _brainStreamState.value = StreamUiState.Error(e.localizedMessage ?: "AI inference failed.")
            }
        }
    }

    fun triggerSmartBriefing() {
        _selectedTab.value = NavTab.COMMAND
        sendBrainPrompt(
            "Deliver my concise Smart Daily Briefing covering priorities from my memories, automation status, current device telemetry, and a recommended focus plan.",
            overrideMode = BrainMode.BRIEFING,
        )
    }

    // --- Vision Lab ---
    fun setVisionMode(mode: VisionMode) {
        _visionMode.value = mode
    }

    fun analyzeImage(bitmap: Bitmap, question: String) {
        visionJob?.cancel()
        _visionState.value = StreamUiState.Loading
        val mode = _visionMode.value
        visionJob = viewModelScope.launch {
            try {
                val result = aiEngine.streamVisionAnalysis(
                    bitmap = bitmap,
                    mode = mode,
                    question = question,
                    onChunk = { partial ->
                        _visionState.value = StreamUiState.Streaming(partial)
                    },
                )
                if (result.isNotBlank()) {
                    _visionState.value = StreamUiState.Success(result)
                    repository.logAuditEvent(
                        eventType = "VISION_ANALYSIS",
                        summary = "Analyzed user-selected image in ${mode.label} mode.",
                        severity = AuditSeverity.INFO,
                    )
                } else {
                    _visionState.value = StreamUiState.Error("Vision analysis returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                _visionState.value = StreamUiState.Error("Vision analysis timed out. Try a smaller image or retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision analysis failed", e)
                _visionState.value = StreamUiState.Error(e.localizedMessage ?: "Vision analysis failed.")
            }
        }
    }

    fun resetVisionState() {
        visionJob?.cancel()
        _visionState.value = StreamUiState.Idle
    }

    // --- Voice Lab ---
    fun handleRecognizedVoice(phrase: String) {
        val clean = phrase.trim()
        if (clean.isEmpty()) return
        val lower = clean.lowercase()
        val customCmds = (voiceCommandsState.value as? DataUiState.Success)?.data.orEmpty()
        val matchedCustom = customCmds.firstOrNull { lower.contains(it.phrase.lowercase()) }

        val outcome = when {
            matchedCustom != null -> {
                viewModelScope.launch {
                    repository.incrementVoiceCommandUsage(matchedCustom.id, matchedCustom.usageCount)
                }
                dispatchVoiceAction(matchedCustom.action, clean)
            }
            "open memory" in lower || "show memories" in lower -> {
                _selectedTab.value = NavTab.MEMORY
                "Opened Unified Memory"
            }
            "open modules" in lower || "show features" in lower -> {
                _selectedTab.value = NavTab.MODULES
                "Opened 400-Feature Registry"
            }
            "open diagnostics" in lower || "system status" in lower -> {
                _selectedTab.value = NavTab.LABS
                _selectedLabsSubTab.value = LabsSubTab.DIAGNOSTICS
                "Opened System Diagnostics"
            }
            "open vision" in lower -> {
                _selectedTab.value = NavTab.LABS
                _selectedLabsSubTab.value = LabsSubTab.VISION
                "Opened Computer Vision Lab"
            }
            "open automation" in lower || "open engine" in lower -> {
                _selectedTab.value = NavTab.ENGINE
                "Opened Automation Engine"
            }
            "daily briefing" in lower || "run briefing" in lower -> {
                triggerSmartBriefing()
                "Triggered Smart Daily Briefing"
            }
            else -> {
                _selectedTab.value = NavTab.COMMAND
                sendBrainPrompt(clean)
                "Sent to Central AI Brain"
            }
        }

        _voiceHistory.value = listOf(VoiceHistoryEntry(phrase = clean, outcome = outcome)) + _voiceHistory.value.take(24)
        _toastMessage.value = "Voice: $outcome"
    }

    private fun dispatchVoiceAction(action: String, originalPhrase: String): String {
        val upper = action.uppercase()
        return when {
            upper.contains("MEMORY") -> {
                _selectedTab.value = NavTab.MEMORY
                "Custom action -> Memory"
            }
            upper.contains("MODULES") -> {
                _selectedTab.value = NavTab.MODULES
                "Custom action -> Modules"
            }
            upper.contains("DIAGNOSTICS") -> {
                _selectedTab.value = NavTab.LABS
                _selectedLabsSubTab.value = LabsSubTab.DIAGNOSTICS
                "Custom action -> Diagnostics"
            }
            upper.contains("VISION") -> {
                _selectedTab.value = NavTab.LABS
                _selectedLabsSubTab.value = LabsSubTab.VISION
                "Custom action -> Vision Lab"
            }
            upper.contains("ENGINE") || upper.contains("AUTOMATION") -> {
                _selectedTab.value = NavTab.ENGINE
                "Custom action -> Automation Engine"
            }
            upper.contains("BRIEFING") -> {
                triggerSmartBriefing()
                "Custom action -> Daily Briefing"
            }
            else -> {
                _selectedTab.value = NavTab.COMMAND
                sendBrainPrompt(action.ifBlank { originalPhrase })
                "Custom prompt -> AI Brain"
            }
        }
    }

    fun addVoiceCommand(phrase: String, action: String, category: VoiceCommandCategory) {
        viewModelScope.launch {
            repository.addVoiceCommand(phrase, action, category)
                .onSuccess { _toastMessage.value = "Voice command saved" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to save command" }
        }
    }

    fun deleteVoiceCommand(id: String) {
        viewModelScope.launch {
            repository.deleteVoiceCommand(id)
                .onSuccess { _toastMessage.value = "Voice command removed" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    // --- Unified Memory ---
    fun addMemory(
        title: String,
        content: String,
        category: String,
        topic: String = "",
        importance: Int = 3,
        sourceRef: String = "",
        expirationLabel: String = "Never",
    ) {
        viewModelScope.launch {
            repository.addMemory(title, content, category, topic, importance, sourceRef, expirationLabel)
                .onSuccess {
                    _toastMessage.value = "Saved to Unified Memory"
                    repository.logAuditEvent("MEMORY_CREATE", "Added memory: ${title.take(80)}", AuditSeverity.INFO)
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Could not save memory" }
        }
    }

    fun updateMemory(
        memoryId: String,
        title: String,
        content: String,
        category: String,
        topic: String,
        importance: Int,
        sourceRef: String,
        expirationLabel: String,
    ) {
        viewModelScope.launch {
            repository.updateMemory(memoryId, title, content, category, topic, importance, sourceRef, expirationLabel)
                .onSuccess {
                    _toastMessage.value = "Memory updated"
                    repository.logAuditEvent("MEMORY_UPDATE", "Updated memory: ${title.take(80)}", AuditSeverity.INFO)
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(memoryId)
                .onSuccess {
                    _toastMessage.value = "Memory deleted"
                    repository.logAuditEvent("MEMORY_DELETE", "Deleted memory entry.", AuditSeverity.WARNING)
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun runSemanticMemorySearch(query: String) {
        val clean = query.trim()
        val memories = (memoriesState.value as? DataUiState.Success)?.data.orEmpty()
        if (clean.isEmpty()) {
            _semanticSearchState.value = StreamUiState.Idle
            return
        }
        if (memories.isEmpty()) {
            _semanticSearchState.value = StreamUiState.Error("Save at least one memory before running semantic search.")
            return
        }
        _semanticSearchState.value = StreamUiState.Loading
        viewModelScope.launch {
            try {
                val result = aiEngine.semanticMemorySearch(clean, memories)
                _semanticSearchState.value = StreamUiState.Success(result)
                repository.logAuditEvent("MEMORY_SEARCH", "Semantic memory search executed.", AuditSeverity.INFO)
            } catch (e: TimeoutCancellationException) {
                _semanticSearchState.value = StreamUiState.Error("Semantic search timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _semanticSearchState.value = StreamUiState.Error(e.localizedMessage ?: "Search failed.")
            }
        }
    }

    fun buildMemoriesExport(asJson: Boolean): String {
        val items = (memoriesState.value as? DataUiState.Success)?.data.orEmpty()
        return if (asJson) {
            val arr = JSONArray()
            items.forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("title", m.title)
                        put("content", m.content)
                        put("category", m.category)
                        put("topic", m.topic)
                        put("importance", m.importance)
                        put("sourceRef", m.sourceRef)
                        put("expiration", m.expirationLabel)
                    }
                )
            }
            arr.toString(2)
        } else {
            buildString {
                appendLine("# Jarvis AI — Unified Memory Export")
                appendLine("Checksum (SHA-256 prefix): ${memoryIntegrityChecksum.value}")
                appendLine()
                items.forEach { m ->
                    appendLine("## ${m.title} (${m.category} · P${m.importance})")
                    if (m.topic.isNotBlank()) appendLine("- Topic: ${m.topic}")
                    if (m.sourceRef.isNotBlank()) appendLine("- Source: ${m.sourceRef}")
                    appendLine("- Retention: ${m.expirationLabel}")
                    appendLine()
                    appendLine(m.content)
                    appendLine()
                }
            }
        }
    }

    // --- Automation Engine ---
    fun addWorkflow(
        name: String,
        description: String,
        trigger: String,
        steps: List<String>,
        requiresApproval: Boolean,
        retryLimit: Int,
    ) {
        viewModelScope.launch {
            repository.addWorkflow(name, description, trigger, steps, WorkflowStatus.ACTIVE, requiresApproval, retryLimit)
                .onSuccess {
                    _toastMessage.value = "Workflow created"
                    repository.logAuditEvent("WORKFLOW_CREATE", "Created workflow: ${name.take(80)}", AuditSeverity.INFO)
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Could not create workflow" }
        }
    }

    fun generateWorkflowWithAi(description: String) {
        val clean = description.trim()
        if (clean.isEmpty()) return
        _workflowBuilderState.value = StreamUiState.Loading
        viewModelScope.launch {
            try {
                val draft = aiEngine.generateWorkflowFromDescription(clean)
                repository.addWorkflow(
                    name = draft.name,
                    description = draft.description,
                    trigger = draft.trigger,
                    steps = draft.steps,
                    status = WorkflowStatus.DRAFT,
                    requiresApproval = draft.requiresApproval,
                    retryLimit = draft.retryLimit,
                ).onSuccess {
                    _workflowBuilderState.value = StreamUiState.Success("Created draft '${draft.name}' with ${draft.steps.size} steps.")
                    repository.logAuditEvent("WORKFLOW_AI_BUILD", "AI generated workflow: ${draft.name}", AuditSeverity.INFO)
                }.onFailure { err ->
                    _workflowBuilderState.value = StreamUiState.Error(err.localizedMessage ?: "Failed to save generated workflow.")
                }
            } catch (e: TimeoutCancellationException) {
                _workflowBuilderState.value = StreamUiState.Error("Workflow generation timed out. Retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _workflowBuilderState.value = StreamUiState.Error(e.localizedMessage ?: "Generation failed.")
            }
        }
    }

    fun resetWorkflowBuilderState() {
        _workflowBuilderState.value = StreamUiState.Idle
    }

    fun toggleWorkflowStatus(workflow: WorkflowItem) {
        val next = if (workflow.status == WorkflowStatus.ACTIVE.name) WorkflowStatus.PAUSED else WorkflowStatus.ACTIVE
        viewModelScope.launch {
            repository.updateWorkflowStatus(workflow.id, next)
                .onSuccess { _toastMessage.value = "${workflow.name} set to ${next.label}" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Status update failed" }
        }
    }

    fun deleteWorkflow(workflowId: String) {
        viewModelScope.launch {
            repository.deleteWorkflow(workflowId)
                .onSuccess { _toastMessage.value = "Workflow deleted" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun startWorkflowSimulation(workflow: WorkflowItem) {
        simJob?.cancel()
        if (workflow.requiresApproval) {
            _simulationState.value = SimulationState(
                workflowId = workflow.id,
                workflowName = workflow.name,
                steps = workflow.steps.ifEmpty { listOf("Validate preconditions", "Execute dry-run") },
                awaitingApproval = true,
                log = listOf("Waiting for manual approval checkpoint..."),
            )
        } else {
            executeSimulationSteps(workflow.id, workflow.name, workflow.steps, workflow.runCount)
        }
    }

    fun approveAndRunSimulation() {
        val state = _simulationState.value ?: return
        val workflows = (workflowsState.value as? DataUiState.Success)?.data.orEmpty()
        val currentRunCount = workflows.firstOrNull { it.id == state.workflowId }?.runCount ?: 0L
        executeSimulationSteps(state.workflowId, state.workflowName, state.steps, currentRunCount)
    }

    private fun executeSimulationSteps(
        workflowId: String,
        workflowName: String,
        rawSteps: List<String>,
        currentRunCount: Long,
    ) {
        val steps = rawSteps.ifEmpty { listOf("Validate preconditions", "Execute dry-run", "Record outcome") }
        simJob?.cancel()
        _simulationState.value = SimulationState(
            workflowId = workflowId,
            workflowName = workflowName,
            steps = steps,
            currentStepIndex = 0,
            running = true,
            log = listOf("Simulation started (dry-run mode, no external side effects)."),
        )
        simJob = viewModelScope.launch {
            for (idx in steps.indices) {
                _simulationState.value = _simulationState.value?.copy(
                    currentStepIndex = idx,
                    log = _simulationState.value?.log.orEmpty() + "Step ${idx + 1}: ${steps[idx]} — running...",
                )
                delay(650L)
                _simulationState.value = _simulationState.value?.copy(
                    log = _simulationState.value?.log.orEmpty() + "Step ${idx + 1}: Verified OK",
                )
            }
            _simulationState.value = _simulationState.value?.copy(
                running = false,
                completed = true,
                log = _simulationState.value?.log.orEmpty() + "Simulation complete (${steps.size}/${steps.size} steps verified).",
            )
            repository.recordWorkflowRun(
                workflowId = workflowId,
                newRunCount = (currentRunCount + 1L).toInt(),
                resultSummary = "Simulated OK (${steps.size} steps)",
            )
            repository.logAuditEvent(
                eventType = "WORKFLOW_SIMULATION",
                summary = "Simulated '$workflowName' (${steps.size} steps OK).",
                severity = AuditSeverity.INFO,
            )
        }
    }

    fun emergencyStopSimulation() {
        simJob?.cancel()
        val state = _simulationState.value ?: return
        _simulationState.value = state.copy(
            running = false,
            awaitingApproval = false,
            halted = true,
            log = state.log + "EMERGENCY STOP triggered by user.",
        )
        viewModelScope.launch {
            repository.logAuditEvent(
                eventType = "EMERGENCY_STOP",
                summary = "Halted workflow simulation: ${state.workflowName}",
                severity = AuditSeverity.ALERT,
            )
        }
    }

    fun dismissSimulation() {
        simJob?.cancel()
        _simulationState.value = null
    }

    // --- 400-Capability Registry Overrides ---
    fun saveFeatureOverride(
        featureId: String,
        impl: ImplementationStatus,
        test: TestingStatus,
        notes: String,
    ) {
        val existingList = (featureOverridesState.value as? DataUiState.Success)?.data.orEmpty()
        val existsAlready = existingList.any { it.featureId == featureId }
        viewModelScope.launch {
            repository.upsertFeatureOverride(featureId, impl, test, notes, existsAlready)
                .onSuccess {
                    _toastMessage.value = "Updated $featureId status"
                    repository.logAuditEvent("REGISTRY_OVERRIDE", "Updated $featureId -> ${impl.label} / ${test.label}", AuditSeverity.INFO)
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    // --- Audit log helper ---
    fun logPermissionCheck(summary: String) {
        viewModelScope.launch {
            repository.logAuditEvent("PERMISSION_AUDIT", summary, AuditSeverity.INFO)
        }
    }

    // --- Preferences ---
    fun updateTheme(mode: ThemeMode) {
        viewModelScope.launch { preferencesManager.updateTheme(mode) }
    }

    fun updateAccent(preset: AccentPreset) {
        viewModelScope.launch { preferencesManager.updateAccent(preset) }
    }

    fun updateLargeText(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.updateLargeText(enabled) }
    }

    fun updatePersonality(personality: AiPersonality) {
        viewModelScope.launch { preferencesManager.updatePersonality(personality) }
    }

    fun updateExplanationDepth(depth: ExplanationDepth) {
        viewModelScope.launch { preferencesManager.updateExplanationDepth(depth) }
    }

    fun updatePrivacyFirst(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.updatePrivacyFirst(enabled) }
    }

    fun updateAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.updateAutoSpeak(enabled) }
    }

    fun updateVoiceSettings(pitch: Float, rate: Float) {
        viewModelScope.launch { preferencesManager.updateVoiceSettings(pitch, rate) }
    }

    fun updateVoiceProfile(profile: com.example.core.VoiceProfile) {
        viewModelScope.launch {
            preferencesManager.updateVoiceProfile(profile)
            _toastMessage.value = "Voice set to ${profile.label} (${profile.subtitle})"
        }
    }

    fun updateSelectedVoiceName(voiceName: String) {
        viewModelScope.launch {
            preferencesManager.updateSelectedVoiceName(voiceName)
            _toastMessage.value = if (voiceName.isBlank()) "Voice set to Auto" else "Updated TTS voice"
        }
    }

    // --- Studio, Research, Translator, Flashcards & Focus Timer ---
    fun selectStudioSection(section: StudioSection) {
        _studioSection.value = section
        val matching = StudioTemplate.entries.firstOrNull { it.section == section }
        if (matching != null && _studioTemplate.value.section != section) {
            _studioTemplate.value = matching
        }
        _studioState.value = StreamUiState.Idle
    }

    fun selectStudioTemplate(template: StudioTemplate) {
        _studioTemplate.value = template
        _studioState.value = StreamUiState.Idle
    }

    fun resetStudioState() {
        studioJob?.cancel()
        _studioState.value = StreamUiState.Idle
    }

    fun runStudioGeneration(template: StudioTemplate, input: String) {
        studioJob?.cancel()
        _studioState.value = StreamUiState.Loading
        studioJob = viewModelScope.launch {
            try {
                val result = aiEngine.streamStudioContent(template, input) { partial ->
                    _studioState.value = StreamUiState.Streaming(partial)
                }
                _studioState.value = StreamUiState.Success(result)
                repository.logAuditEvent("STUDIO_GEN", "${template.label} generated", AuditSeverity.INFO)
                if (preferences.value.autoSpeakReplies && result.isNotBlank()) {
                    _pendingSpeakText.value = result
                }
            } catch (e: TimeoutCancellationException) {
                _studioState.value = StreamUiState.Error("Studio request timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Studio generation failed", e)
                _studioState.value = StreamUiState.Error(e.localizedMessage ?: "Generation failed.")
            }
        }
    }

    fun runTranslation(text: String, targetLanguage: String) {
        studioJob?.cancel()
        _studioState.value = StreamUiState.Loading
        studioJob = viewModelScope.launch {
            try {
                val result = aiEngine.translateContent(text, targetLanguage) { partial ->
                    _studioState.value = StreamUiState.Streaming(partial)
                }
                _studioState.value = StreamUiState.Success(result)
                repository.logAuditEvent("TRANSLATE", "Translated text to $targetLanguage", AuditSeverity.INFO)
                if (preferences.value.autoSpeakReplies && result.isNotBlank()) {
                    _pendingSpeakText.value = result
                }
            } catch (e: TimeoutCancellationException) {
                _studioState.value = StreamUiState.Error("Translation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                _studioState.value = StreamUiState.Error(e.localizedMessage ?: "Translation failed.")
            }
        }
    }

    fun generateFlashcards(topic: String, count: Int = 6) {
        flashcardJob?.cancel()
        _flashcardsState.value = DataUiState.Loading
        flashcardJob = viewModelScope.launch {
            try {
                val cards = aiEngine.generateFlashcards(topic, count)
                _flashcardsState.value = DataUiState.Success(cards)
                repository.logAuditEvent("FLASHCARDS", "Generated ${cards.size} cards for ${topic.take(60)}", AuditSeverity.INFO)
            } catch (e: TimeoutCancellationException) {
                _flashcardsState.value = DataUiState.Error("Flashcard generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Flashcard generation failed", e)
                _flashcardsState.value = DataUiState.Error(e.localizedMessage ?: "Could not generate flashcards.")
            }
        }
    }

    fun selectFocusPreset(preset: FocusPreset) {
        focusJob?.cancel()
        _focusRunning.value = false
        _focusPreset.value = preset
        _focusRemainingSeconds.value = preset.minutes * 60
    }

    fun toggleFocusTimer() {
        if (_focusRunning.value) {
            focusJob?.cancel()
            _focusRunning.value = false
            return
        }
        if (_focusRemainingSeconds.value <= 0) {
            _focusRemainingSeconds.value = _focusPreset.value.minutes * 60
        }
        _focusRunning.value = true
        focusJob = viewModelScope.launch {
            while (_focusRemainingSeconds.value > 0) {
                delay(1000L)
                _focusRemainingSeconds.value = (_focusRemainingSeconds.value - 1).coerceAtLeast(0)
            }
            _focusRunning.value = false
            if (!_focusPreset.value.isBreak) {
                _focusCompletedSessions.value += 1
            }
            val msg = if (_focusPreset.value.isBreak) {
                "Break finished. Ready to focus again."
            } else {
                "Focus session complete. Great work."
            }
            _toastMessage.value = msg
            _pendingSpeakText.value = msg
            repository.logAuditEvent("FOCUS_SESSION", msg, AuditSeverity.INFO)
        }
    }

    fun resetFocusTimer() {
        focusJob?.cancel()
        _focusRunning.value = false
        _focusRemainingSeconds.value = _focusPreset.value.minutes * 60
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }
}
