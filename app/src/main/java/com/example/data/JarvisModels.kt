package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FeatureAvailability(val label: String) {
    ONLINE("Online"),
    OFFLINE("Offline"),
    HYBRID("Hybrid"),
}

enum class ImplementationStatus(val label: String) {
    IMPLEMENTED("Implemented"),
    PARTIAL("Partial"),
    PLANNED("Planned"),
}

enum class TestingStatus(val label: String) {
    VERIFIED("Verified"),
    IN_TESTING("In Testing"),
    NOT_TESTED("Not Tested"),
}

enum class FeatureLaunchTarget {
    NONE,
    BRAIN_GENERAL,
    BRAIN_PLANNER,
    BRAIN_DEBATE,
    BRAIN_DECOMPOSER,
    BRAIN_DECISION,
    BRAIN_WRITING,
    BRAIN_LEARNING,
    BRAIN_DEVELOPER,
    BRAIN_BRIEFING,
    VISION_LAB,
    VOICE_LAB,
    DIAGNOSTICS_LAB,
    PERMISSIONS_LAB,
    MEMORY_HUB,
    AUTOMATION_ENGINE,
    SETTINGS_THEME,
}

data class CapabilitySpec(
    val id: String,
    val number: Int,
    val moduleNumber: Int,
    val moduleName: String,
    val title: String,
    val description: String,
    val permissions: String,
    val dependencies: String,
    val availability: FeatureAvailability,
    val implementationStatus: ImplementationStatus,
    val testingStatus: TestingStatus,
    val launchTarget: FeatureLaunchTarget = FeatureLaunchTarget.NONE,
)

enum class MemoryCategory(val label: String) {
    Personal("Personal"),
    Project("Project"),
    Research("Research"),
    Decision("Decision"),
    Voice("Voice"),
    Vision("Vision"),
    Developer("Developer"),
    Learning("Learning"),
}

enum class ExpirationOption(val label: String) {
    Never("Never"),
    SevenDays("7 Days"),
    ThirtyDays("30 Days"),
    NinetyDays("90 Days"),
}

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = MemoryCategory.Personal.label,
    val topic: String = "",
    val importance: Long = 3L,
    val sourceRef: String = "",
    val expirationLabel: String = ExpirationOption.Never.label,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class WorkflowStatus(val label: String) {
    ACTIVE("ACTIVE"),
    PAUSED("PAUSED"),
    DRAFT("DRAFT"),
}

@Keep
@IgnoreExtraProperties
data class WorkflowItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val trigger: String = "",
    val steps: List<String> = emptyList(),
    val status: String = WorkflowStatus.DRAFT.name,
    val requiresApproval: Boolean = true,
    val retryLimit: Long = 1L,
    val runCount: Long = 0L,
    val lastRunResult: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FeatureOverride(
    @DocumentId val id: String = "",
    val userId: String = "",
    val featureId: String = "",
    val implementationStatus: String = ImplementationStatus.PLANNED.name,
    val testingStatus: String = TestingStatus.NOT_TESTED.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class VoiceCommandCategory(val label: String) {
    NAVIGATION("NAVIGATION"),
    BRAIN("BRAIN"),
    MEMORY("MEMORY"),
    AUTOMATION("AUTOMATION"),
    CUSTOM("CUSTOM"),
}

@Keep
@IgnoreExtraProperties
data class VoiceCommandItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val phrase: String = "",
    val action: String = "",
    val category: String = VoiceCommandCategory.CUSTOM.name,
    val usageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class AuditSeverity(val label: String) {
    INFO("INFO"),
    WARNING("WARNING"),
    ALERT("ALERT"),
}

@Keep
@IgnoreExtraProperties
data class AuditLogItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "",
    val summary: String = "",
    val severity: String = AuditSeverity.INFO.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class ChatMessage(
    val id: String,
    val role: String, // "user" or "model"
    val text: String,
    val modeLabel: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

enum class BrainMode(
    val label: String,
    val shortLabel: String,
    val systemHint: String,
) {
    GENERAL(
        label = "General Assistant",
        shortLabel = "Assistant",
        systemHint = "You are Jarvis AI, a sharp, concise, deeply capable unified personal assistant. Provide clear, actionable responses with calibrated confidence and follow-up suggestions when useful."
    ),
    PLANNER(
        label = "Multi-Step Planner",
        shortLabel = "Planner",
        systemHint = "Decompose the user's objective into a numbered multi-step execution plan with prerequisites, risks, time estimates, dependencies, and verification checkpoints."
    ),
    DEBATE(
        label = "Multi-Agent Debate",
        shortLabel = "Debate",
        systemHint = "Run a structured 3-perspective analysis: [Architect] proposes the optimal approach, [Skeptic] identifies contradictions, edge cases, and failure modes, and [Synthesizer] delivers the final verified recommendation with a confidence level."
    ),
    DECOMPOSER(
        label = "Instruction Decomposer",
        shortLabel = "Decompose",
        systemHint = "Break complex or ambiguous instructions into clear atomic sub-tasks. Highlight any ambiguities and ask clarifying questions only where needed."
    ),
    DECISION(
        label = "Decision Comparison",
        shortLabel = "Compare",
        systemHint = "Compare options side by side across criteria (cost, speed, reliability, maintainability, risk) using clean structured bullets and end with a reasoned recommendation."
    ),
    WRITING(
        label = "Comms & Tone Coach",
        shortLabel = "Comms",
        systemHint = "Analyze message tone and intent, improve clarity and professionalism, or draft concise replies. Offer one crisp primary version and one brief alternative."
    ),
    LEARNING(
        label = "Adaptive Tutor & Quiz",
        shortLabel = "Learn",
        systemHint = "Teach concepts step by step using prerequisites, analogies, flashcards, and short interactive quiz checks. Highlight common weak spots and formulas."
    ),
    DEVELOPER(
        label = "Developer Intelligence",
        shortLabel = "Dev",
        systemHint = "Act as a senior software architect. Explain architecture, Kotlin/SQL code, build errors, test cases, and complexity clearly with minimal fluff."
    ),
    BRIEFING(
        label = "Smart Daily Briefing",
        shortLabel = "Briefing",
        systemHint = "Produce a crisp executive daily briefing prioritizing high-importance memories, active automations, focus session guidance, and recommended next actions."
    ),
}

enum class AiPersonality(val label: String, val directive: String) {
    PRECISE("Precise", "Keep answers crisp, analytical, and structured."),
    COACH("Coach", "Be encouraging, proactive, and suggest smart next steps."),
    EXECUTIVE("Executive", "Lead with the bottom-line answer, then terse bullet points."),
    SOCRATIC("Socratic", "Guide understanding through thoughtful questions and reasoning."),
}

enum class ExplanationDepth(val label: String, val directive: String) {
    BRIEF("Brief", "Keep responses under 120 words unless code or steps require more."),
    BALANCED("Balanced", "Provide moderate detail with concrete examples."),
    DEEP("Deep", "Provide thorough technical depth, edge cases, and rationale."),
}

enum class VisionMode(val label: String, val promptTemplate: String) {
    SCENE("Object & Scene", "Identify primary objects, context, layout, and notable details in this image."),
    QA("Visual Q&A", "Answer the user's question accurately using only what is visible in the image."),
    DOCUMENT("Document Layout", "Extract structured headings, key text, tables, and action items from this document image."),
    SCREENSHOT("Screenshot Explain", "Explain what this screenshot shows, highlight any errors or controls, and suggest next steps."),
    CHART("Chart & Diagram", "Interpret the axes, series, flow relationships, trends, and key takeaways from this chart or diagram."),
    HANDWRITING("Handwriting Notes", "Transcribe visible handwritten text carefully and organize it into clean bullet notes."),
    TRANSLATE("Visual Translate", "Detect visible text, transcribe it, and translate it cleanly into English (or note if already in English)."),
    QUALITY("Photo Quality", "Evaluate lighting, focus, framing, composition, and suggest specific improvements."),
    PRODUCT("Product ID", "Describe the product/item visible, distinguishing features, specs shown, and helpful identification notes."),
    QR_NOTES("Codes & Text", "Read any visible labels, serials, QR/barcode context, or key reference text."),
}

sealed interface StreamUiState {
    data object Idle : StreamUiState
    data object Loading : StreamUiState
    data class Streaming(val text: String) : StreamUiState
    data class Success(val text: String) : StreamUiState
    data class Error(val message: String) : StreamUiState
}
