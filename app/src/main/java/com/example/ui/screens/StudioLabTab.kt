package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.FlashcardDraft
import com.example.core.FocusPreset
import com.example.core.StudioSection
import com.example.core.StudioTemplate
import com.example.core.TRANSLATION_LANGUAGES
import com.example.data.MemoryCategory
import com.example.data.StreamUiState
import com.example.ui.DataUiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JarvisCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSpec
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.TelemetryBlue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioLabTab(
    selectedSection: StudioSection,
    selectedTemplate: StudioTemplate,
    studioState: StreamUiState,
    flashcardsState: DataUiState<List<FlashcardDraft>>,
    focusPreset: FocusPreset,
    focusRemainingSeconds: Int,
    focusRunning: Boolean,
    focusCompletedSessions: Int,
    onSelectSection: (StudioSection) -> Unit,
    onSelectTemplate: (StudioTemplate) -> Unit,
    onGenerateStudio: (StudioTemplate, String) -> Unit,
    onTranslate: (String, String) -> Unit,
    onResetStudio: () -> Unit,
    onGenerateFlashcards: (String, Int) -> Unit,
    onSelectFocusPreset: (FocusPreset) -> Unit,
    onToggleFocusTimer: () -> Unit,
    onResetFocusTimer: () -> Unit,
    onSaveToMemory: (String, String, String) -> Unit,
    onSpeakText: (String) -> Unit,
    onShowToast: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text("Jarvis Studio", style = MaterialTheme.typography.titleLarge)
            Text(
                "Creative Studio · Research · Quiz · Translate · Focus Timer",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Section chips
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StudioSection.entries.forEach { section ->
                FilterChip(
                    selected = selectedSection == section,
                    onClick = { onSelectSection(section) },
                    label = { Text(section.label) },
                    modifier = Modifier.testTag("studio_section_${section.name.lowercase()}"),
                )
            }
        }

        when (selectedSection) {
            StudioSection.CREATIVE, StudioSection.RESEARCH -> TemplateGeneratorPanel(
                section = selectedSection,
                selectedTemplate = selectedTemplate,
                streamState = studioState,
                onSelectTemplate = onSelectTemplate,
                onGenerate = onGenerateStudio,
                onReset = onResetStudio,
                onSaveToMemory = onSaveToMemory,
                onSpeakText = onSpeakText,
                onShowToast = onShowToast,
            )
            StudioSection.LEARNING -> FlashcardQuizPanel(
                flashcardsState = flashcardsState,
                onGenerate = onGenerateFlashcards,
                onSpeakText = onSpeakText,
                onSaveToMemory = onSaveToMemory,
            )
            StudioSection.TRANSLATE -> TranslatorPanel(
                streamState = studioState,
                onTranslate = onTranslate,
                onReset = onResetStudio,
                onSpeakText = onSpeakText,
                onSaveToMemory = onSaveToMemory,
                onShowToast = onShowToast,
            )
            StudioSection.FOCUS -> FocusTimerPanel(
                preset = focusPreset,
                remainingSeconds = focusRemainingSeconds,
                running = focusRunning,
                completedSessions = focusCompletedSessions,
                onSelectPreset = onSelectFocusPreset,
                onToggle = onToggleFocusTimer,
                onReset = onResetFocusTimer,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateGeneratorPanel(
    section: StudioSection,
    selectedTemplate: StudioTemplate,
    streamState: StreamUiState,
    onSelectTemplate: (StudioTemplate) -> Unit,
    onGenerate: (StudioTemplate, String) -> Unit,
    onReset: () -> Unit,
    onSaveToMemory: (String, String, String) -> Unit,
    onSpeakText: (String) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val templates = remember(section) { StudioTemplate.entries.filter { it.section == section } }
    val active = if (selectedTemplate.section == section) selectedTemplate else templates.first()
    var promptText by remember(active) { mutableStateOf("") }
    val isBusy = streamState is StreamUiState.Loading || streamState is StreamUiState.Streaming

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        templates.forEach { tpl ->
            FilterChip(
                selected = active == tpl,
                onClick = { onSelectTemplate(tpl) },
                label = { Text(tpl.label) },
                modifier = Modifier.testTag("studio_tpl_${tpl.name.lowercase()}"),
            )
        }
    }

    OutlinedTextField(
        value = promptText,
        onValueChange = { promptText = it },
        label = { Text(active.label) },
        placeholder = { Text(active.placeholder) },
        minLines = 3,
        maxLines = 6,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_prompt_input"),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = {
                if (promptText.isNotBlank()) {
                    onGenerate(active, promptText.trim())
                }
            },
            enabled = promptText.isNotBlank() && !isBusy,
            modifier = Modifier
                .weight(1f)
                .testTag("studio_generate_button"),
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isBusy) "Generating..." else "Generate")
        }
        if (streamState !is StreamUiState.Idle) {
            OutlinedButton(onClick = onReset) {
                Text("Clear")
            }
        }
    }

    StudioOutputCard(
        title = "${active.section.label} · ${active.label}",
        streamState = streamState,
        memoryCategory = if (section == StudioSection.RESEARCH) MemoryCategory.Research.label else MemoryCategory.Project.label,
        onSpeakText = onSpeakText,
        onSaveToMemory = onSaveToMemory,
        onShowToast = onShowToast,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TranslatorPanel(
    streamState: StreamUiState,
    onTranslate: (String, String) -> Unit,
    onReset: () -> Unit,
    onSpeakText: (String) -> Unit,
    onSaveToMemory: (String, String, String) -> Unit,
    onShowToast: (String) -> Unit,
) {
    var sourceText by remember { mutableStateOf("") }
    var targetLanguage by remember { mutableStateOf("Hindi") }
    val isBusy = streamState is StreamUiState.Loading || streamState is StreamUiState.Streaming

    JarvisCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Target Language", style = MaterialTheme.typography.titleSmall)
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                TRANSLATION_LANGUAGES.forEach { lang ->
                    FilterChip(
                        selected = targetLanguage == lang,
                        onClick = { targetLanguage = lang },
                        label = { Text(lang) },
                        modifier = Modifier.testTag("translate_lang_${lang.lowercase()}"),
                    )
                }
            }
        }
    }

    OutlinedTextField(
        value = sourceText,
        onValueChange = { sourceText = it },
        label = { Text("Text to translate") },
        placeholder = { Text("Enter English, Hindi, or any phrase...") },
        minLines = 3,
        maxLines = 6,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("translate_source_input"),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = { if (sourceText.isNotBlank()) onTranslate(sourceText.trim(), targetLanguage) },
            enabled = sourceText.isNotBlank() && !isBusy,
            modifier = Modifier
                .weight(1f)
                .testTag("translate_run_button"),
        ) {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isBusy) "Translating..." else "Translate to $targetLanguage")
        }
        if (streamState !is StreamUiState.Idle) {
            OutlinedButton(onClick = onReset) { Text("Clear") }
        }
    }

    StudioOutputCard(
        title = "Translation · $targetLanguage",
        streamState = streamState,
        memoryCategory = MemoryCategory.Learning.label,
        onSpeakText = onSpeakText,
        onSaveToMemory = onSaveToMemory,
        onShowToast = onShowToast,
    )
}

@Composable
private fun StudioOutputCard(
    title: String,
    streamState: StreamUiState,
    memoryCategory: String,
    onSpeakText: (String) -> Unit,
    onSaveToMemory: (String, String, String) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    when (streamState) {
        is StreamUiState.Idle -> Unit
        is StreamUiState.Loading -> JarvisCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Generating with Jarvis AI...", style = MaterialTheme.typography.bodyMedium)
            }
        }
        is StreamUiState.Error -> Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = streamState.message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(14.dp),
            )
        }
        is StreamUiState.Streaming, is StreamUiState.Success -> {
            val content = if (streamState is StreamUiState.Streaming) streamState.text else (streamState as StreamUiState.Success).text
            val isDone = streamState is StreamUiState.Success
            JarvisCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        StatusPill(if (isDone) "READY" else "LIVE", if (isDone) EmeraldLive else TelemetryBlue)
                    }
                    Text(content, style = MaterialTheme.typography.bodyMedium)
                    if (isDone) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(content))
                                    onShowToast("Copied to clipboard")
                                },
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy output", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onSpeakText(content) }) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Speak output", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onSaveToMemory(title, content, memoryCategory) }) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save to memory", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardQuizPanel(
    flashcardsState: DataUiState<List<FlashcardDraft>>,
    onGenerate: (String, Int) -> Unit,
    onSpeakText: (String) -> Unit,
    onSaveToMemory: (String, String, String) -> Unit,
) {
    var topic by remember { mutableStateOf("") }
    var cardIndex by remember { mutableIntStateOf(0) }
    var showAnswer by remember { mutableStateOf(false) }
    var showHint by remember { mutableStateOf(false) }
    var masteredCount by remember { mutableIntStateOf(0) }

    OutlinedTextField(
        value = topic,
        onValueChange = { topic = it },
        label = { Text("Study Topic or Concept") },
        placeholder = { Text("e.g., Kotlin Coroutines, Solar System, Indian History...") },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("flashcard_topic_input"),
    )

    Button(
        onClick = {
            if (topic.isNotBlank()) {
                cardIndex = 0
                showAnswer = false
                showHint = false
                masteredCount = 0
                onGenerate(topic.trim(), 6)
            }
        },
        enabled = topic.isNotBlank() && flashcardsState !is DataUiState.Loading,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("generate_flashcards_button"),
    ) {
        Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Generate 6 Flashcards")
    }

    when (flashcardsState) {
        is DataUiState.Loading -> JarvisCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Building active-recall quiz deck...", style = MaterialTheme.typography.bodyMedium)
            }
        }
        is DataUiState.Error -> Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                flashcardsState.message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(14.dp),
            )
        }
        is DataUiState.Success -> {
            val cards = flashcardsState.data
            if (cards.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Rounded.School,
                    title = "No quiz deck yet",
                    subtitle = "Enter any subject above to generate interactive active-recall flashcards powered by Gemini.",
                )
            } else {
                val safeIdx = cardIndex.coerceIn(0, cards.lastIndex)
                val card = cards[safeIdx]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill("CARD ${safeIdx + 1} / ${cards.size}", TelemetryBlue)
                    StatusPill("MASTERED $masteredCount", EmeraldLive)
                }

                JarvisCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAnswer = !showAnswer }
                        .testTag("flashcard_card"),
                    backgroundColor = if (showAnswer) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (showAnswer) "ANSWER" else "QUESTION (Tap to flip)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (showAnswer) card.answer else card.question,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        if (!showAnswer && showHint && card.hint.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = "Hint: ${card.hint}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberSpec,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { showHint = true },
                        enabled = !showAnswer && card.hint.isNotBlank(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hint")
                    }
                    IconButton(onClick = { onSpeakText(if (showAnswer) card.answer else card.question) }) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Speak card")
                    }
                    IconButton(
                        onClick = {
                            onSaveToMemory(
                                "Flashcard · ${topic.ifBlank { "Study" }}",
                                "Q: ${card.question}\nA: ${card.answer}",
                                MemoryCategory.Learning.label,
                            )
                        },
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save flashcard", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            showAnswer = false
                            showHint = false
                            cardIndex = (safeIdx + 1) % cards.size
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Review Later")
                    }
                    Button(
                        onClick = {
                            masteredCount = (masteredCount + 1).coerceAtMost(cards.size)
                            showAnswer = false
                            showHint = false
                            cardIndex = (safeIdx + 1) % cards.size
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Got It")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusTimerPanel(
    preset: FocusPreset,
    remainingSeconds: Int,
    running: Boolean,
    completedSessions: Int,
    onSelectPreset: (FocusPreset) -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit,
) {
    val totalSeconds = (preset.minutes * 60).coerceAtLeast(1)
    val progress = (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60
    val formatted = "%02d:%02d".format(minutes, seconds)
    val ringColor = if (preset.isBreak) EmeraldLive else MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FocusPreset.entries.forEach { p ->
            FilterChip(
                selected = preset == p,
                onClick = { onSelectPreset(p) },
                label = { Text(p.label) },
                modifier = Modifier.testTag("focus_preset_${p.name.lowercase()}"),
            )
        }
    }

    JarvisCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    text = if (running) (if (preset.isBreak) "RESTING" else "FOCUSING") else "PAUSED",
                    color = if (running) ringColor else AmberSpec,
                )
                StatusPill("SESSIONS: $completedSessions", TelemetryBlue)
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(196.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke,
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = stroke,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onToggle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_toggle_button"),
                ) {
                    Icon(
                        if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (running) "Pause" else "Start")
                }
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("focus_reset_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset")
                }
            }
            if (remainingSeconds == 0) {
                Text(
                    text = "Session complete! Select a break or start your next round.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldLive,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
