package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DeviceTelemetrySnapshot
import com.example.core.JarvisPreferences
import com.example.data.BrainMode
import com.example.data.ChatMessage
import com.example.data.MemoryCategory
import com.example.data.StreamUiState
import com.example.ui.LabsSubTab
import com.example.ui.NavTab
import com.example.ui.components.JarvisCard
import com.example.ui.components.MetricChip
import com.example.ui.components.NeuralCoreOrb
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSpec
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.TelemetryBlue

@Composable
fun CommandScreen(
    messages: List<ChatMessage>,
    streamState: StreamUiState,
    brainMode: BrainMode,
    temporaryChatMode: Boolean,
    preferences: JarvisPreferences,
    telemetry: DeviceTelemetrySnapshot?,
    capabilitySummary: Triple<Int, Int, Int>,
    onSelectMode: (BrainMode) -> Unit,
    onToggleTemporaryMode: (Boolean) -> Unit,
    onSendPrompt: (String) -> Unit,
    onClearChat: () -> Unit,
    onSaveToMemory: (String, String, String) -> Unit,
    onSpeakText: (String) -> Unit,
    onQuickBriefing: () -> Unit,
    onNavigateTab: (NavTab) -> Unit,
    onNavigateLabs: (LabsSubTab) -> Unit,
    onOpenSettings: () -> Unit,
    onShowToast: (String) -> Unit = {},
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isBusy = streamState is StreamUiState.Loading || streamState is StreamUiState.Streaming

    LaunchedEffect(messages.size, streamState is StreamUiState.Streaming) {
        if (messages.isNotEmpty() || isBusy) {
            val target = (messages.size + 1).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    val (implementedCount, partialCount, plannedCount) = capabilitySummary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 820.dp),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero Header Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(22.dp)),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_jarvis_core_banner_1797679631582),
                        contentDescription = stringResource(id = R.string.cd_core_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xF0070B12),
                                        Color(0xBB070B12),
                                        Color(0x44070B12),
                                    )
                                )
                            ),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = if (isBusy) "THINKING" else if (preferences.privacyFirstMode) "PRIVACY-FIRST" else "CORE ONLINE",
                                    color = if (isBusy) TelemetryBlue else if (preferences.privacyFirstMode) AmberSpec else EmeraldLive,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                if (temporaryChatMode) {
                                    StatusPill(text = "EPHEMERAL", color = AmberSpec)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Jarvis AI Core",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFEBF2FF),
                            )
                            Text(
                                text = "${preferences.personality.label} · ${preferences.explanationDepth.label} · Gemini Failover Ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFAEC2DF),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            NeuralCoreOrb(
                                active = isBusy,
                                modifier = Modifier.size(64.dp),
                                accentColor = MaterialTheme.colorScheme.primary,
                            )
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("open_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = stringResource(id = R.string.cd_settings),
                                    tint = Color(0xFFD6E4FA),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Honest 400-Capability Counters + Telemetry Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricChip(
                        label = "IMPLEMENTED",
                        value = "$implementedCount",
                        accent = EmeraldLive,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateTab(NavTab.MODULES) },
                    )
                    MetricChip(
                        label = "PARTIAL",
                        value = "$partialCount",
                        accent = TelemetryBlue,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateTab(NavTab.MODULES) },
                    )
                    MetricChip(
                        label = "PLANNED",
                        value = "$plannedCount",
                        accent = AmberSpec,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateTab(NavTab.MODULES) },
                    )
                }
            }

            // Quick Actions Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionTile("Briefing", Icons.Rounded.AutoAwesome) { onQuickBriefing() }
                    QuickActionTile("Studio", Icons.Rounded.AutoAwesome) { onNavigateLabs(LabsSubTab.STUDIO) }
                    QuickActionTile("Vision", Icons.Rounded.Visibility) { onNavigateLabs(LabsSubTab.VISION) }
                    QuickActionTile("Voice", Icons.Rounded.Mic) { onNavigateLabs(LabsSubTab.VOICE) }
                    QuickActionTile("System", Icons.Rounded.MonitorHeart) { onNavigateLabs(LabsSubTab.DIAGNOSTICS) }
                    QuickActionTile("Memory", Icons.Rounded.Memory) { onNavigateTab(NavTab.MEMORY) }
                    QuickActionTile("Automate", Icons.Rounded.Bolt) { onNavigateTab(NavTab.ENGINE) }
                }
            }

            // Real Device Telemetry Mini Bar
            if (telemetry != null) {
                item {
                    JarvisCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "RAM ${"%.1f".format(telemetry.ramUsedGb)}/${"%.1f".format(telemetry.ramTotalGb)}G",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "BAT ${if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "N/A"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldLive,
                            )
                            Text(
                                text = telemetry.networkStatus.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Mode Picker & Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Central AI Brain",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onToggleTemporaryMode(!temporaryChatMode) },
                                modifier = Modifier.testTag("toggle_temp_chat_button"),
                            ) {
                                Icon(
                                    imageVector = if (temporaryChatMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Shield,
                                    contentDescription = "Toggle temporary private chat",
                                    tint = if (temporaryChatMode) AmberSpec else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (messages.isNotEmpty()) {
                                IconButton(
                                    onClick = onClearChat,
                                    modifier = Modifier.testTag("clear_chat_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(id = R.string.cd_clear_chat),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BrainMode.entries.forEach { mode ->
                            val selected = mode == brainMode
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectMode(mode) },
                                label = {
                                    Text(
                                        text = mode.shortLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("brain_mode_${mode.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // Starter Prompts if chat empty
            if (messages.isEmpty() && streamState is StreamUiState.Idle) {
                item {
                    val suggestions = when (brainMode) {
                        BrainMode.DEBATE -> listOf(
                            "Debate: Room local-first vs Cloud Firestore for personal notes.",
                            "Should I learn Rust or Go next as an Android engineer?",
                        )
                        BrainMode.PLANNER -> listOf(
                            "Create a 7-day plan to launch a polished Android productivity app.",
                            "Plan a focused 90-minute deep-work session agenda.",
                        )
                        BrainMode.DEVELOPER -> listOf(
                            "Explain coroutine structured concurrency and CancellationException.",
                            "Suggest unit tests for a Firestore repository layer.",
                        )
                        else -> listOf(
                            "Compare Kotlin Compose vs Flutter for cross-platform MVPs.",
                            "आज की मेरी दिनचर्या को बेहतर बनाने के लिए 5 स्मार्ट सुझाव दो।",
                            "Break down building a personal knowledge base into simple steps.",
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions.forEach { prompt ->
                            JarvisCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSendPrompt(prompt) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Messages
            items(messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    onSave = {
                        onSaveToMemory(
                            "Brain · ${msg.modeLabel}",
                            msg.text,
                            MemoryCategory.Personal.label,
                        )
                    },
                    onSpeak = { onSpeakText(msg.text) },
                    onCopy = { onShowToast("Reply copied to clipboard") },
                )
            }

            // Active Loading / Streaming / Error
            item {
                AnimatedVisibility(visible = streamState is StreamUiState.Loading) {
                    JarvisCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Reasoning via ${brainMode.label}...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (streamState is StreamUiState.Streaming) {
                    ChatBubble(
                        message = ChatMessage(
                            id = "streaming",
                            role = "model",
                            text = streamState.text,
                            modeLabel = "${brainMode.shortLabel} · LIVE",
                        ),
                        onSave = {},
                        onSpeak = {},
                        showActions = false,
                    )
                }
                if (streamState is StreamUiState.Error) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = streamState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }

        // Composer Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { onNavigateLabs(LabsSubTab.VOICE) },
                    modifier = Modifier.testTag("composer_mic_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = stringResource(id = R.string.cd_voice_input),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = "Ask Jarvis (${brainMode.shortLabel})...",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("brain_prompt_input"),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = if (inputText.isNotBlank() && !isBusy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = inputText.isNotBlank() && !isBusy) {
                            val toSend = inputText
                            inputText = ""
                            onSendPrompt(toSend)
                        }
                        .testTag("send_brain_prompt_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(id = R.string.cd_send_message),
                            tint = if (inputText.isNotBlank() && !isBusy) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onSave: () -> Unit,
    onSpeak: () -> Unit,
    onCopy: () -> Unit = {},
    showActions: Boolean = true,
) {
    val isUser = message.role == "user"
    val clipboard = LocalClipboardManager.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        JarvisCard(
            modifier = Modifier.widthIn(max = 340.dp),
            backgroundColor = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            borderColor = if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isUser) "YOU" else "JARVIS · ${message.modeLabel.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isUser) MaterialTheme.colorScheme.primary else TelemetryBlue,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!isUser && showActions) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(message.text))
                                onCopy()
                            },
                            modifier = Modifier.testTag("copy_reply_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy reply",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onSpeak,
                            modifier = Modifier.testTag("speak_reply_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Read reply aloud",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onSave,
                            modifier = Modifier.testTag("save_reply_memory_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = "Save reply to memory",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
