package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.JarvisPreferences
import com.example.data.AiPersonality
import com.example.data.ExplanationDepth
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    userEmail: String?,
    userName: String?,
    preferences: JarvisPreferences,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateAccent: (AccentPreset) -> Unit,
    onUpdateLargeText: (Boolean) -> Unit,
    onUpdatePersonality: (AiPersonality) -> Unit,
    onUpdateDepth: (ExplanationDepth) -> Unit,
    onUpdatePrivacyFirst: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Jarvis Control Settings", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = listOfNotNull(userName, userEmail).joinToString(" · ").ifBlank { "Google Account Connected" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider()

            Text("Theme", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = preferences.themeMode == mode,
                        onClick = { onUpdateTheme(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }

            Text("Dynamic Accent", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AccentPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = preferences.accentPreset == preset,
                        onClick = { onUpdateAccent(preset) },
                        label = { Text(preset.label) },
                    )
                }
            }

            Text("AI Personality Profile", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AiPersonality.entries.forEach { persona ->
                    FilterChip(
                        selected = preferences.personality == persona,
                        onClick = { onUpdatePersonality(persona) },
                        label = { Text(persona.label) },
                    )
                }
            }

            Text("Explanation Depth", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ExplanationDepth.entries.forEach { depth ->
                    FilterChip(
                        selected = preferences.explanationDepth == depth,
                        onClick = { onUpdateDepth(depth) },
                        label = { Text(depth.label) },
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Large-Text Interface", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Scales typography up 15% across all screens.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = preferences.largeText, onCheckedChange = onUpdateLargeText)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Privacy-First Mode", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Withholds personal memories and device telemetry from AI prompts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = preferences.privacyFirstMode, onCheckedChange = onUpdatePrivacyFirst)
            }

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_out_button"),
            ) {
                Text(stringResource(id = R.string.sign_out))
            }
        }
    }
}
