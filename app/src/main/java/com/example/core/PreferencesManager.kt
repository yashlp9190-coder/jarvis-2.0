package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.AiPersonality
import com.example.data.ExplanationDepth
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore by preferencesDataStore(name = "jarvis_preferences")

data class JarvisPreferences(
    val themeMode: ThemeMode = ThemeMode.OBSIDIAN,
    val accentPreset: AccentPreset = AccentPreset.CYAN,
    val largeText: Boolean = false,
    val personality: AiPersonality = AiPersonality.PRECISE,
    val explanationDepth: ExplanationDepth = ExplanationDepth.BALANCED,
    val privacyFirstMode: Boolean = false,
    val autoSpeakReplies: Boolean = false,
    val voiceProfile: VoiceProfile = VoiceProfile.JARVIS_MALE,
    val selectedVoiceName: String = "",
    val voicePitch: Float = VoiceProfile.JARVIS_MALE.defaultPitch,
    val voiceRate: Float = VoiceProfile.JARVIS_MALE.defaultRate,
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val LARGE_TEXT = booleanPreferencesKey("large_text")
        val PERSONALITY = stringPreferencesKey("personality")
        val EXPLANATION_DEPTH = stringPreferencesKey("explanation_depth")
        val PRIVACY_FIRST = booleanPreferencesKey("privacy_first")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val VOICE_PROFILE = stringPreferencesKey("voice_profile")
        val SELECTED_VOICE_NAME = stringPreferencesKey("selected_voice_name")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_RATE = floatPreferencesKey("voice_rate")
    }

    val preferencesFlow: Flow<JarvisPreferences> = context.jarvisDataStore.data.map { prefs ->
        val profile = VoiceProfile.entries.firstOrNull { it.name == prefs[Keys.VOICE_PROFILE] }
            ?: VoiceProfile.JARVIS_MALE
        JarvisPreferences(
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.OBSIDIAN,
            accentPreset = AccentPreset.entries.firstOrNull { it.name == prefs[Keys.ACCENT_PRESET] } ?: AccentPreset.CYAN,
            largeText = prefs[Keys.LARGE_TEXT] ?: false,
            personality = AiPersonality.entries.firstOrNull { it.name == prefs[Keys.PERSONALITY] } ?: AiPersonality.PRECISE,
            explanationDepth = ExplanationDepth.entries.firstOrNull { it.name == prefs[Keys.EXPLANATION_DEPTH] } ?: ExplanationDepth.BALANCED,
            privacyFirstMode = prefs[Keys.PRIVACY_FIRST] ?: false,
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: false,
            voiceProfile = profile,
            selectedVoiceName = prefs[Keys.SELECTED_VOICE_NAME].orEmpty(),
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: profile.defaultPitch).coerceIn(0.6f, 1.5f),
            voiceRate = (prefs[Keys.VOICE_RATE] ?: profile.defaultRate).coerceIn(0.6f, 1.6f),
        )
    }

    suspend fun updateTheme(mode: ThemeMode) {
        context.jarvisDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateAccent(preset: AccentPreset) {
        context.jarvisDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun updateLargeText(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.LARGE_TEXT] = enabled }
    }

    suspend fun updatePersonality(personality: AiPersonality) {
        context.jarvisDataStore.edit { it[Keys.PERSONALITY] = personality.name }
    }

    suspend fun updateExplanationDepth(depth: ExplanationDepth) {
        context.jarvisDataStore.edit { it[Keys.EXPLANATION_DEPTH] = depth.name }
    }

    suspend fun updatePrivacyFirst(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.PRIVACY_FIRST] = enabled }
    }

    suspend fun updateAutoSpeak(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun updateVoiceProfile(profile: VoiceProfile) {
        context.jarvisDataStore.edit {
            it[Keys.VOICE_PROFILE] = profile.name
            it[Keys.VOICE_PITCH] = profile.defaultPitch
            it[Keys.VOICE_RATE] = profile.defaultRate
            it[Keys.SELECTED_VOICE_NAME] = ""
        }
    }

    suspend fun updateSelectedVoiceName(voiceName: String) {
        context.jarvisDataStore.edit { it[Keys.SELECTED_VOICE_NAME] = voiceName }
    }

    suspend fun updateVoiceSettings(pitch: Float, rate: Float) {
        context.jarvisDataStore.edit {
            it[Keys.VOICE_PITCH] = pitch.coerceIn(0.6f, 1.5f)
            it[Keys.VOICE_RATE] = rate.coerceIn(0.6f, 1.6f)
        }
    }
}
