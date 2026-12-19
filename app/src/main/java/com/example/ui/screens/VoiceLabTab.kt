package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.InstalledVoiceOption
import com.example.core.JarvisPreferences
import com.example.core.VoiceGender
import com.example.core.VoiceProfile
import com.example.data.VoiceCommandCategory
import com.example.data.VoiceCommandItem
import com.example.ui.VoiceHistoryEntry
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JarvisCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.theme.AmberSpec
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.TelemetryBlue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceLabTab(
    preferences: JarvisPreferences,
    availableVoices: List<InstalledVoiceOption>,
    activeVoiceLabel: String,
    voiceCommands: List<VoiceCommandItem>,
    voiceHistory: List<VoiceHistoryEntry>,
    onVoiceResult: (String) -> Unit,
    onAddCommand: (String, String, VoiceCommandCategory) -> Unit,
    onDeleteCommand: (String) -> Unit,
    onUpdateVoiceSettings: (Float, Float) -> Unit,
    onUpdateVoiceProfile: (VoiceProfile) -> Unit,
    onSelectVoiceName: (String) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onSpeakSample: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onRefreshPermissions: () -> Unit,
) {
    var showVoiceList by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var isListening by remember { mutableStateOf(false) }
    var rmsDb by remember { mutableFloatStateOf(0f) }
    var transcript by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("Idle · Ready") }
    var showAddDialog by remember { mutableStateOf(false) }

    val recognizerAvailable = remember { SpeechRecognizer.isRecognitionAvailable(context) }
    val speechRecognizer = remember {
        if (recognizerAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                statusText = "Listening..."
            }
            override fun onBeginningOfSpeech() {
                statusText = "Hearing speech..."
            }
            override fun onRmsChanged(rmsdB: Float) {
                rmsDb = rmsdB.coerceAtLeast(0f)
            }
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                isListening = false
                rmsDb = 0f
                statusText = "Processing transcript..."
            }
            override fun onError(error: Int) {
                isListening = false
                rmsDb = 0f
                statusText = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "No speech matched. Try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                    else -> "Voice engine status code $error"
                }
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                rmsDb = 0f
                val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (best.isNotBlank()) {
                    transcript = best
                    statusText = "Captured: \"$best\""
                } else {
                    statusText = "No text returned."
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    transcript = partial
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    fun startDictation() {
        val sr = speechRecognizer ?: run {
            statusText = "Speech recognition service unavailable on this device."
            return
        }
        onStopSpeaking()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        sr.startListening(intent)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onRefreshPermissions()
        if (granted) {
            startDictation()
        } else {
            statusText = "Microphone permission denied. You can still type commands below."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Voice Intelligence", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Live SpeechRecognizer · TTS · Custom Dictionary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusPill(
                text = if (isListening) "LISTENING" else "READY",
                color = if (isListening) CrimsonAlert else EmeraldLive,
            )
        }

        // Waveform & Listening Dashboard
        JarvisCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VoiceWaveformVisualizer(
                    isActive = isListening,
                    rmsLevel = rmsDb,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    barColor = if (isListening) CrimsonAlert else MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!recognizerAvailable) {
                    Text(
                        text = "Tip: This device image does not bundle a SpeechRecognizer backend. Type a phrase below to test offline vocabulary and custom dictionary routing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberSpec,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            if (isListening) {
                                speechRecognizer?.stopListening()
                                isListening = false
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) startDictation()
                                else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        colors = if (isListening) {
                            ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_listen_button"),
                    ) {
                        Icon(
                            if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isListening) "Stop" else "Listen")
                    }
                    OutlinedButton(
                        onClick = onStopSpeaking,
                        modifier = Modifier.testTag("voice_stop_tts_button"),
                    ) {
                        Text("Mute TTS")
                    }
                }
            }
        }

        // Editable transcript & dispatch
        OutlinedTextField(
            value = transcript,
            onValueChange = { transcript = it },
            label = { Text("Command / Transcript (editable before dispatch)") },
            placeholder = { Text("Try: 'open memory', 'daily briefing', or any AI prompt") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_transcript_input"),
        )
        Button(
            onClick = {
                val cmd = transcript.trim()
                if (cmd.isNotEmpty()) {
                    onVoiceResult(cmd)
                    transcript = ""
                }
            },
            enabled = transcript.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dispatch_voice_command_button"),
        ) {
            Text("Execute Voice Command")
        }

        // Voice Response Customization (Male/Female Voice Profiles + Engine Selector)
        JarvisCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text("Voice Response Settings", style = MaterialTheme.typography.titleMedium)
                    }
                    StatusPill(
                        text = when (preferences.voiceProfile.gender) {
                            VoiceGender.MALE -> "MALE"
                            VoiceGender.FEMALE -> "FEMALE"
                            VoiceGender.ANY -> "AUTO"
                        },
                        color = if (preferences.voiceProfile.gender == VoiceGender.MALE) EmeraldLive else TelemetryBlue,
                    )
                }

                Text(
                    text = "Active Voice: $activeVoiceLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text("Voice Profile", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    VoiceProfile.entries.forEach { profile ->
                        FilterChip(
                            selected = preferences.voiceProfile == profile,
                            onClick = { onUpdateVoiceProfile(profile) },
                            label = { Text(profile.label) },
                            modifier = Modifier.testTag("voice_profile_${profile.name.lowercase()}"),
                        )
                    }
                }
                Text(
                    text = preferences.voiceProfile.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onSpeakSample("Good evening. Jarvis male voice synthesis is online and calibrated.") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_test_en_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test English")
                    }
                    OutlinedButton(
                        onClick = { onSpeakSample("नमस्ते, मैं जार्विस हूँ। आपकी सेवा के लिए तैयार हूँ।") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_test_hi_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Hindi")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Auto-speak AI replies", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = preferences.autoSpeakReplies,
                        onCheckedChange = onToggleAutoSpeak,
                        modifier = Modifier.testTag("voice_auto_speak_switch"),
                    )
                }
                Text("Pitch: ${"%.2f".format(preferences.voicePitch)} (lower = deeper male tone)", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = preferences.voicePitch,
                    onValueChange = { onUpdateVoiceSettings(it, preferences.voiceRate) },
                    valueRange = 0.6f..1.5f,
                )
                Text("Rate: ${"%.2f".format(preferences.voiceRate)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = preferences.voiceRate,
                    onValueChange = { onUpdateVoiceSettings(preferences.voicePitch, it) },
                    valueRange = 0.6f..1.6f,
                )

                if (availableVoices.isNotEmpty()) {
                    TextButton(
                        onClick = { showVoiceList = !showVoiceList },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_device_voices_button"),
                    ) {
                        Text(
                            if (showVoiceList) "Hide Device Voices (${availableVoices.size})"
                            else "Choose Specific Device Voice (${availableVoices.size})",
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            if (showVoiceList) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle device voice list",
                        )
                    }
                    if (showVoiceList) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = if (preferences.selectedVoiceName.isBlank()) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectVoiceName("") },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Auto-pick best ${preferences.voiceProfile.label} voice", style = MaterialTheme.typography.bodySmall)
                                    if (preferences.selectedVoiceName.isBlank()) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            availableVoices.forEach { option ->
                                val isSelected = preferences.selectedVoiceName == option.name
                                Surface(
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectVoiceName(option.name) },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(option.displayName, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        StatusPill(
                                            text = option.genderLabel,
                                            color = if (option.genderLabel == "MALE") EmeraldLive else TelemetryBlue,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Custom Voice Dictionary
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Custom Voice Dictionary (${voiceCommands.size})", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_voice_command_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add")
            }
        }

        if (voiceCommands.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.Mic,
                title = "No custom phrases yet",
                subtitle = "Built-in offline commands work immediately: 'open memory', 'open modules', 'open diagnostics', 'daily briefing'.",
            )
        } else {
            voiceCommands.forEach { cmd ->
                JarvisCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("\"${cmd.phrase}\"", style = MaterialTheme.typography.titleSmall)
                                StatusPill(cmd.category, TelemetryBlue)
                            }
                            Text(
                                text = "Action: ${cmd.action} · Used ${cmd.usageCount}x",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteCommand(cmd.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete voice command")
                        }
                    }
                }
            }
        }

        if (voiceHistory.isNotEmpty()) {
            Text("Session History", style = MaterialTheme.typography.titleMedium)
            voiceHistory.take(8).forEach { entry ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(entry.phrase, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(entry.outcome, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var phrase by remember { mutableStateOf("") }
        var action by remember { mutableStateOf("NAV:MEMORY") }
        var category by remember { mutableStateOf(VoiceCommandCategory.NAVIGATION) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Voice Command") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = phrase,
                        onValueChange = { phrase = it.take(120) },
                        label = { Text("Spoken Phrase") },
                        placeholder = { Text("e.g., check system health") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = action,
                        onValueChange = { action = it.take(200) },
                        label = { Text("Action or AI Prompt") },
                        placeholder = { Text("NAV:DIAGNOSTICS or prompt text") },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            VoiceCommandCategory.NAVIGATION,
                            VoiceCommandCategory.BRAIN,
                            VoiceCommandCategory.MEMORY,
                        ).forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.name.take(5)) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (phrase.isNotBlank() && action.isNotBlank()) {
                            onAddCommand(phrase, action, category)
                            showAddDialog = false
                        }
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}
