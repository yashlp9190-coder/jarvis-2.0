package com.example.core

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AiPersonality
import com.example.data.BrainMode
import com.example.data.ChatMessage
import com.example.data.ExplanationDepth
import com.example.data.MemoryItem
import com.example.data.VisionMode
import com.example.data.WorkflowItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "JarvisAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeneratedWorkflowDraft(
    val name: String,
    val description: String,
    val trigger: String,
    val steps: List<String>,
    val requiresApproval: Boolean,
    val retryLimit: Int,
)

class JarvisAiEngine {
    private val systemPromptBase = """
        You are JARVIS AI, the single central intelligence brain uniting Personal Intelligence, Voice, Vision, Research, Productivity, Communication, Learning, Developer Intelligence, Unified Memory, Automation, Security, and System Diagnostics.
        Follow these rules:
        1. Be honest about capabilities: clearly distinguish advice/drafts from real OS actions that require user approval.
        2. Never fabricate device telemetry, external API calls, or permissions.
        3. Respond with clean formatting suitable for a mobile screen (concise headings/bullets, no sprawling walls of text).
    """.trimIndent()

    private fun createGeneralModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(systemPromptBase) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryModel by lazy {
        createGeneralModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createGeneralModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val workflowSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "name" to Schema.string(description = "Short automation workflow name (3-50 chars)"),
                "description" to Schema.string(description = "One-sentence summary of what the workflow achieves"),
                "trigger" to Schema.string(description = "When the workflow starts, e.g. Daily 08:00 or Manual"),
                "steps" to Schema.array(
                    items = Schema.string(description = "Clear actionable step under 120 chars"),
                    description = "Ordered steps (2 to 8 items)"
                ),
                "requiresApproval" to Schema.boolean(description = "True if human approval checkpoint is advised"),
                "retryLimit" to Schema.integer(description = "Recommended retry count from 0 to 5"),
            )
        )
    }

    private fun createWorkflowModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = workflowSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryWorkflowModel by lazy {
        createWorkflowModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackWorkflowModel by lazy {
        createWorkflowModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val flashcardSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "cards" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string(description = "Clear study question or prompt (max 180 chars)"),
                            "answer" to Schema.string(description = "Accurate, concise answer (max 320 chars)"),
                            "hint" to Schema.string(description = "Short helpful clue (max 100 chars)"),
                        )
                    ),
                    description = "Study flashcards list"
                )
            )
        )
    }

    private fun createFlashcardModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = flashcardSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryFlashcardModel by lazy {
        createFlashcardModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackFlashcardModel by lazy {
        createFlashcardModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; switching to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatTurn(
        userMessage: String,
        history: List<ChatMessage>,
        mode: BrainMode,
        personality: AiPersonality,
        depth: ExplanationDepth,
        contextSnippet: String,
        onChunk: (String) -> Unit,
    ): String {
        val chatHistory = history.takeLast(10).map { msg ->
            content(if (msg.role == "user") "user" else "model") { text(msg.text) }
        }
        val contextualPrompt = buildString {
            appendLine("[Mode: ${mode.label}] ${mode.systemHint}")
            appendLine("[Personality: ${personality.label}] ${personality.directive}")
            appendLine("[Depth: ${depth.label}] ${depth.directive}")
            if (contextSnippet.isNotBlank()) {
                appendLine("[Shared Context]\n$contextSnippet")
            }
            appendLine("\nUser request: $userMessage")
        }

        return runWithFallback { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(contextualPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun streamVisionAnalysis(
        bitmap: Bitmap,
        mode: VisionMode,
        question: String,
        onChunk: (String) -> Unit,
    ): String {
        val prompt = content {
            image(bitmap)
            text(
                buildString {
                    appendLine("Analysis Mode: ${mode.label}")
                    appendLine(mode.promptTemplate)
                    if (question.isNotBlank()) {
                        appendLine("User question / focus: $question")
                    }
                    appendLine("Keep findings accurate, structured, and clearly flag uncertainty if something is illegible.")
                }
            )
        }

        return runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun semanticMemorySearch(
        query: String,
        memories: List<MemoryItem>,
    ): String {
        val indexBlock = memories.take(30).joinToString("\n") { mem ->
            "- [${mem.category} | P${mem.importance}] ${mem.title}: ${mem.content.take(220)}"
        }
        val prompt = """
            The user wants to search their Unified Memory System by meaning.
            Query: "$query"
            Stored memories:
            $indexBlock

            Rank the most relevant memories, synthesize key insights, flag any potential contradictions or duplicates, and suggest 1 next action. If nothing matches, state that clearly.
        """.trimIndent()

        return runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }
    }

    suspend fun generateWorkflowFromDescription(
        description: String,
    ): GeneratedWorkflowDraft {
        val prompt = "Design a practical, safe automation workflow for Jarvis AI based on this request: $description"
        val rawJson = runWithFallback(
            primary = primaryWorkflowModel,
            fallback = fallbackWorkflowModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty workflow blueprint.")
        }
        val json = JSONObject(rawJson)
        val stepsArr = json.optJSONArray("steps")
        val steps = if (stepsArr != null) {
            (0 until stepsArr.length()).mapNotNull { i ->
                stepsArr.optString(i).takeIf { it.isNotBlank() }
            }.take(12)
        } else {
            emptyList()
        }
        return GeneratedWorkflowDraft(
            name = json.optString("name", "Custom Workflow").take(100),
            description = json.optString("description", "").take(500),
            trigger = json.optString("trigger", "Manual").take(120),
            steps = steps.ifEmpty { listOf("Review objective", "Execute action", "Verify completion") },
            requiresApproval = json.optBoolean("requiresApproval", true),
            retryLimit = json.optInt("retryLimit", 1).coerceIn(0, 5),
        )
    }

    suspend fun streamStudioContent(
        template: StudioTemplate,
        userInput: String,
        onChunk: (String) -> Unit,
    ): String {
        val prompt = """
            [Studio Module: ${template.section.label} · ${template.label}]
            Directive: ${template.systemDirective}

            User Input:
            $userInput
        """.trimIndent()

        return runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun translateContent(
        text: String,
        targetLanguage: String,
        onChunk: (String) -> Unit,
    ): String {
        val prompt = """
            Translate the following text accurately and naturally into $targetLanguage.
            Keep formatting and meaning intact.
            Output:
            1) Translation in $targetLanguage
            2) If $targetLanguage uses a non-Latin script (like Hindi, Marathi, Japanese, Arabic, Tamil, Gujarati), add a short pronunciation line (Transliteration).
            3) Note 1 cultural or tone nuance if relevant.

            Source text:
            $text
        """.trimIndent()

        return runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun generateFlashcards(
        topic: String,
        count: Int = 6,
    ): List<FlashcardDraft> {
        val safeCount = count.coerceIn(3, 10)
        val prompt = "Create exactly $safeCount active-recall study flashcards for: $topic. Mix foundational and practical questions."
        val rawJson = runWithFallback(
            primary = primaryFlashcardModel,
            fallback = fallbackFlashcardModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned empty flashcards.")
        }
        val arr = JSONObject(rawJson).optJSONArray("cards")
            ?: throw IllegalStateException("Flashcard response missing cards array.")
        val result = mutableListOf<FlashcardDraft>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val q = obj.optString("question").trim()
            val a = obj.optString("answer").trim()
            if (q.isNotEmpty() && a.isNotEmpty()) {
                result.add(
                    FlashcardDraft(
                        question = q,
                        answer = a,
                        hint = obj.optString("hint").trim(),
                    )
                )
            }
        }
        if (result.isEmpty()) {
            throw IllegalStateException("Could not parse valid flashcards.")
        }
        return result
    }

    fun buildSharedContextSnippet(
        memories: List<MemoryItem>,
        workflows: List<WorkflowItem>,
        telemetry: DeviceTelemetrySnapshot?,
        privacyFirst: Boolean,
    ): String {
        if (privacyFirst) {
            return "Privacy-First Mode is ON: personal memories and telemetry are withheld from prompts."
        }
        return buildString {
            if (telemetry != null) {
                appendLine("Device: ${telemetry.deviceModel}, ${telemetry.androidVersion}, Battery ${telemetry.batteryPercent}% (${if (telemetry.isCharging) "charging" else "discharging"}), Net: ${telemetry.networkStatus}, RAM ${"%.1f".format(telemetry.ramUsedGb)}/${"%.1f".format(telemetry.ramTotalGb)} GB")
            }
            if (memories.isNotEmpty()) {
                val topMemories = memories.sortedByDescending { it.importance }.take(5)
                appendLine("High-priority memories:")
                topMemories.forEach { m ->
                    appendLine("• [${m.category}] ${m.title}: ${m.content.take(120)}")
                }
            }
            if (workflows.isNotEmpty()) {
                val activeCount = workflows.count { it.status == "ACTIVE" }
                appendLine("Automations: ${workflows.size} total ($activeCount active)")
            }
        }.trim()
    }
}
