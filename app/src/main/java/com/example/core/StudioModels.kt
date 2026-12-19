package com.example.core

data class FlashcardDraft(
    val question: String,
    val answer: String,
    val hint: String,
)

enum class StudioSection(val label: String) {
    CREATIVE("Create"),
    RESEARCH("Research"),
    LEARNING("Quiz"),
    TRANSLATE("Translate"),
    FOCUS("Focus"),
}

enum class StudioTemplate(
    val section: StudioSection,
    val label: String,
    val placeholder: String,
    val systemDirective: String,
) {
    // M13: AI Creative Studio
    STORY_WRITER(
        section = StudioSection.CREATIVE,
        label = "Story & Script",
        placeholder = "Topic, characters, mood, or plot idea...",
        systemDirective = "Write an engaging short story or scene with vivid imagery, crisp dialogue, and a satisfying ending. Format cleanly for mobile reading.",
    ),
    SOCIAL_POSTS(
        section = StudioSection.CREATIVE,
        label = "Social Posts",
        placeholder = "Product, announcement, or theme...",
        systemDirective = "Generate 3 ready-to-post social captions (short punchy, storytelling, and call-to-action) plus 8 relevant hashtags.",
    ),
    PRESENTATION_OUTLINE(
        section = StudioSection.CREATIVE,
        label = "Slide Deck",
        placeholder = "Presentation topic and target audience...",
        systemDirective = "Create a 7-slide presentation outline. For each slide provide: Slide Title, 3 concise bullet points, and 1 visual idea.",
    ),
    VIDEO_SCRIPT(
        section = StudioSection.CREATIVE,
        label = "Video Script",
        placeholder = "YouTube / Reel topic and target duration...",
        systemDirective = "Write a structured video script with Hook (0-5s), Intro, Main Sections with B-roll/visual cues, and closing Call-To-Action.",
    ),
    PROMPT_ENGINEER(
        section = StudioSection.CREATIVE,
        label = "Prompt Polish",
        placeholder = "Paste a rough AI prompt to supercharge...",
        systemDirective = "Rewrite the prompt into a high-precision, structured prompt (Role, Context, Task, Constraints, Output Format). Briefly explain why it improves results.",
    ),
    BRANDING_IDEAS(
        section = StudioSection.CREATIVE,
        label = "Naming & Brand",
        placeholder = "Describe your app, brand, or project...",
        systemDirective = "Suggest 8 memorable brand/product names with one-line positioning taglines and tone notes.",
    ),
    LYRICS_HOOKS(
        section = StudioSection.CREATIVE,
        label = "Lyrics & Hook",
        placeholder = "Mood, language (Hindi/English), and theme...",
        systemDirective = "Write original song lyrics with Verse 1, Chorus/Hook, Verse 2, and Bridge matching the requested mood and language.",
    ),
    MEETING_PREP(
        section = StudioSection.CREATIVE,
        label = "Email / Tone",
        placeholder = "Paste rough email or message + desired tone...",
        systemDirective = "Rewrite the message cleanly in 2 polished variants: Professional & Concise, and Warm & Friendly. Add a crisp subject line if it looks like an email.",
    ),

    // M05: Advanced Research & Knowledge
    MULTI_SOURCE_COMPARE(
        section = StudioSection.RESEARCH,
        label = "Compare",
        placeholder = "Item A vs Item B (or two viewpoints/technologies)...",
        systemDirective = "Provide a structured comparison covering Strengths, Weaknesses, Best Use Cases, Risks, and a clear Recommendation. Be balanced and honest.",
    ),
    FACT_CHECK(
        section = StudioSection.RESEARCH,
        label = "Fact Check",
        placeholder = "Paste a claim or statement to verify...",
        systemDirective = "Analyze the claim critically: state likely verdict (Supported / Partially True / Uncertain / Likely False), explain evidence needed, flag common misconceptions, and list what authoritative sources to check.",
    ),
    RESEARCH_QUESTIONS(
        section = StudioSection.RESEARCH,
        label = "Questions",
        placeholder = "Enter a research topic...",
        systemDirective = "Generate 8 sharp research questions grouped into Foundational, Analytical, Counter-argument, and Future-facing categories, plus suggested knowledge gaps to investigate.",
    ),
    GLOSSARY_BUILDER(
        section = StudioSection.RESEARCH,
        label = "Glossary",
        placeholder = "Domain or complex text to extract terms from...",
        systemDirective = "Build an automatic glossary of 8-12 key terms with plain-language definitions and one short example each.",
    ),
    TIMELINE_BUILDER(
        section = StudioSection.RESEARCH,
        label = "Timeline",
        placeholder = "Historical event, tech evolution, or project...",
        systemDirective = "Create a concise chronological timeline (6-10 milestones) highlighting turning points and cause-effect relationships.",
    ),
    CITATION_HELPER(
        section = StudioSection.RESEARCH,
        label = "Citations",
        placeholder = "Author, year, title, source/URL details...",
        systemDirective = "Format clean citations in APA, MLA, and IEEE styles. Clearly mark any missing fields as [Missing Field] instead of inventing details.",
    ),
    ACTION_ITEMS(
        section = StudioSection.RESEARCH,
        label = "Action Items",
        placeholder = "Paste meeting notes or long text to extract tasks...",
        systemDirective = "Produce: 1) Executive Summary (3 bullets), 2) Action Items table/list with suggested priority and owner if mentioned, and 3) Open Questions / Risks.",
    ),
}

val TRANSLATION_LANGUAGES = listOf(
    "Hindi",
    "English",
    "Marathi",
    "Spanish",
    "French",
    "German",
    "Japanese",
    "Arabic",
    "Tamil",
    "Gujarati",
)

enum class FocusPreset(val label: String, val minutes: Int, val isBreak: Boolean) {
    FOCUS_25("25m Focus", 25, false),
    DEEP_50("50m Deep", 50, false),
    SHORT_5("5m Break", 5, true),
    LONG_15("15m Rest", 15, true),
}
