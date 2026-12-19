package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.DeviceTelemetrySnapshot
import com.example.core.FlashcardDraft
import com.example.core.FocusPreset
import com.example.core.InstalledVoiceOption
import com.example.core.JarvisPreferences
import com.example.core.PermissionAuditEntry
import com.example.core.StudioSection
import com.example.core.StudioTemplate
import com.example.core.VoiceProfile
import com.example.data.AuditLogItem
import com.example.data.StreamUiState
import com.example.data.VisionMode
import com.example.data.VoiceCommandCategory
import com.example.data.VoiceCommandItem
import com.example.ui.LabsSubTab
import com.example.ui.VoiceHistoryEntry

@Composable
fun LabsScreen(
    selectedSubTab: LabsSubTab,
    onSelectSubTab: (LabsSubTab) -> Unit,
    visionMode: VisionMode,
    visionState: StreamUiState,
    onSelectVisionMode: (VisionMode) -> Unit,
    onAnalyzeImage: (Bitmap, String) -> Unit,
    onResetVision: () -> Unit,
    onSaveToMemory: (String, String, String) -> Unit,
    preferences: JarvisPreferences,
    availableVoices: List<InstalledVoiceOption>,
    activeVoiceLabel: String,
    voiceCommands: List<VoiceCommandItem>,
    voiceHistory: List<VoiceHistoryEntry>,
    onVoiceResult: (String) -> Unit,
    onAddVoiceCommand: (String, String, VoiceCommandCategory) -> Unit,
    onDeleteVoiceCommand: (String) -> Unit,
    onUpdateVoiceSettings: (Float, Float) -> Unit,
    onUpdateVoiceProfile: (VoiceProfile) -> Unit,
    onSelectVoiceName: (String) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onSpeakSample: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    telemetry: DeviceTelemetrySnapshot?,
    permissions: List<PermissionAuditEntry>,
    auditLogs: List<AuditLogItem>,
    onRefreshDiagnostics: () -> Unit,
    onLogPermissionAudit: (String) -> Unit,
    onSaveClipboardToMemory: (String) -> Unit,
    onAskBrainAboutText: (String) -> Unit,
    studioSection: StudioSection,
    studioTemplate: StudioTemplate,
    studioState: StreamUiState,
    flashcardsState: com.example.ui.DataUiState<List<FlashcardDraft>>,
    focusPreset: FocusPreset,
    focusRemainingSeconds: Int,
    focusRunning: Boolean,
    focusCompletedSessions: Int,
    onSelectStudioSection: (StudioSection) -> Unit,
    onSelectStudioTemplate: (StudioTemplate) -> Unit,
    onGenerateStudio: (StudioTemplate, String) -> Unit,
    onTranslate: (String, String) -> Unit,
    onResetStudio: () -> Unit,
    onGenerateFlashcards: (String, Int) -> Unit,
    onSelectFocusPreset: (FocusPreset) -> Unit,
    onToggleFocusTimer: () -> Unit,
    onResetFocusTimer: () -> Unit,
    onShowToast: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 820.dp)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        PrimaryTabRow(selectedTabIndex = selectedSubTab.ordinal) {
            LabsSubTab.entries.forEach { tab ->
                Tab(
                    selected = selectedSubTab == tab,
                    onClick = { onSelectSubTab(tab) },
                    text = { Text(tab.label) },
                    modifier = Modifier.testTag("labs_tab_${tab.name.lowercase()}"),
                )
            }
        }
        when (selectedSubTab) {
            LabsSubTab.VISION -> VisionLabTab(
                visionMode = visionMode,
                visionState = visionState,
                onSelectMode = onSelectVisionMode,
                onAnalyze = onAnalyzeImage,
                onReset = onResetVision,
                onSaveToMemory = onSaveToMemory,
            )
            LabsSubTab.VOICE -> VoiceLabTab(
                preferences = preferences,
                availableVoices = availableVoices,
                activeVoiceLabel = activeVoiceLabel,
                voiceCommands = voiceCommands,
                voiceHistory = voiceHistory,
                onVoiceResult = onVoiceResult,
                onAddCommand = onAddVoiceCommand,
                onDeleteCommand = onDeleteVoiceCommand,
                onUpdateVoiceSettings = onUpdateVoiceSettings,
                onUpdateVoiceProfile = onUpdateVoiceProfile,
                onSelectVoiceName = onSelectVoiceName,
                onToggleAutoSpeak = onToggleAutoSpeak,
                onSpeakSample = onSpeakSample,
                onStopSpeaking = onStopSpeaking,
                onRefreshPermissions = onRefreshDiagnostics,
            )
            LabsSubTab.STUDIO -> StudioLabTab(
                selectedSection = studioSection,
                selectedTemplate = studioTemplate,
                studioState = studioState,
                flashcardsState = flashcardsState,
                focusPreset = focusPreset,
                focusRemainingSeconds = focusRemainingSeconds,
                focusRunning = focusRunning,
                focusCompletedSessions = focusCompletedSessions,
                onSelectSection = onSelectStudioSection,
                onSelectTemplate = onSelectStudioTemplate,
                onGenerateStudio = onGenerateStudio,
                onTranslate = onTranslate,
                onResetStudio = onResetStudio,
                onGenerateFlashcards = onGenerateFlashcards,
                onSelectFocusPreset = onSelectFocusPreset,
                onToggleFocusTimer = onToggleFocusTimer,
                onResetFocusTimer = onResetFocusTimer,
                onSaveToMemory = onSaveToMemory,
                onSpeakText = onSpeakSample,
                onShowToast = onShowToast,
            )
            LabsSubTab.DIAGNOSTICS -> DiagnosticsLabTab(
                telemetry = telemetry,
                permissions = permissions,
                auditLogs = auditLogs,
                onRefresh = onRefreshDiagnostics,
                onPermissionActionLogged = onLogPermissionAudit,
                onSaveClipboardToMemory = onSaveClipboardToMemory,
                onAskBrainAboutText = onAskBrainAboutText,
            )
        }
    }
}
