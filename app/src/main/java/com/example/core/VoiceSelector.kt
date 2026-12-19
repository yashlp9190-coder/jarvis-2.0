package com.example.core

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

enum class VoiceGender {
    MALE,
    FEMALE,
    ANY,
}

enum class VoiceProfile(
    val label: String,
    val subtitle: String,
    val gender: VoiceGender,
    val defaultPitch: Float,
    val defaultRate: Float,
) {
    JARVIS_MALE("Jarvis Deep", "Deep calm male", VoiceGender.MALE, 0.80f, 0.96f),
    ATLAS_MALE("Atlas", "Natural warm male", VoiceGender.MALE, 0.92f, 1.00f),
    COMMANDER_MALE("Commander", "Low bold male", VoiceGender.MALE, 0.72f, 0.92f),
    NOVA_FEMALE("Nova", "Clear female", VoiceGender.FEMALE, 1.05f, 1.00f),
    SYSTEM_DEFAULT("System", "Device default", VoiceGender.ANY, 1.00f, 1.00f),
}

data class InstalledVoiceOption(
    val name: String,
    val displayName: String,
    val localeTag: String,
    val genderLabel: String,
    val isOffline: Boolean,
)

private val KNOWN_MALE_VOICE_CODES = listOf(
    "tpd", "tpc", "iom", "rjs", "gbb", "gbd", "enc", "end",
    "hid", "hie", "fis", "cfd", "cft", "x-om", "x-df", "male",
)

private val KNOWN_FEMALE_VOICE_CODES = listOf(
    "sfg", "tpf", "iog", "iol", "iob", "gba", "gbc", "ena", "enb",
    "hia", "hic", "female", "woman",
)

fun containsDevanagari(text: String): Boolean =
    text.any { it in '\u0900'..'\u097F' }

fun detectVoiceGender(voice: Voice): VoiceGender {
    val nameLower = voice.name.lowercase(Locale.ROOT)
    val featuresLower = voice.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()
    val combined = "$nameLower $featuresLower"

    // Check female first so "female" never matches the "male" substring
    if (combined.contains("female") || combined.contains("woman")) {
        return VoiceGender.FEMALE
    }
    if (Regex("\\b(male|man)\\b").containsMatchIn(combined) ||
        nameLower.contains("-male") ||
        nameLower.contains("_male")
    ) {
        return VoiceGender.MALE
    }
    // Check Google TTS voice code tokens (bounded by '-' or '_')
    val tokens = nameLower.split('-', '_', '#', ' ')
    if (tokens.any { it in KNOWN_FEMALE_VOICE_CODES }) return VoiceGender.FEMALE
    if (tokens.any { it in KNOWN_MALE_VOICE_CODES }) return VoiceGender.MALE
    return VoiceGender.ANY
}

fun formatVoiceDisplayName(voice: Voice): String {
    val gender = when (detectVoiceGender(voice)) {
        VoiceGender.MALE -> "Male"
        VoiceGender.FEMALE -> "Female"
        VoiceGender.ANY -> "Standard"
    }
    val offlineTag = if (voice.isNetworkConnectionRequired) "Online" else "Offline"
    val cleanId = voice.name
        .substringAfterLast("-x-")
        .substringBefore("-local")
        .substringBefore("-network")
        .uppercase(Locale.ROOT)
        .take(8)
    val lang = voice.locale?.toLanguageTag().orEmpty()
    return if (cleanId.isNotBlank() && lang.isNotBlank()) {
        "$lang · $cleanId ($gender, $offlineTag)"
    } else {
        "${voice.name.take(22)} ($gender)"
    }
}

fun listInstalledVoiceOptions(
    tts: TextToSpeech,
    preferredLocale: Locale = Locale.getDefault(),
): List<InstalledVoiceOption> {
    val voices = runCatching { tts.voices }.getOrNull().orEmpty()
    if (voices.isEmpty()) return emptyList()

    val preferredLang = preferredLocale.language.lowercase(Locale.ROOT)
    val filtered = voices.filter { v ->
        val lang = v.locale?.language?.lowercase(Locale.ROOT).orEmpty()
        lang == preferredLang || lang == "en" || lang == "hi"
    }.ifEmpty { voices }

    return filtered
        .sortedWith(
            compareByDescending<Voice> { detectVoiceGender(it) == VoiceGender.MALE }
                .thenByDescending { !it.isNetworkConnectionRequired }
                .thenByDescending { it.quality }
                .thenBy { it.name },
        )
        .take(24)
        .map { v ->
            val genderLabel = when (detectVoiceGender(v)) {
                VoiceGender.MALE -> "MALE"
                VoiceGender.FEMALE -> "FEMALE"
                VoiceGender.ANY -> "STD"
            }
            InstalledVoiceOption(
                name = v.name,
                displayName = formatVoiceDisplayName(v),
                localeTag = v.locale?.toLanguageTag().orEmpty(),
                genderLabel = genderLabel,
                isOffline = !v.isNetworkConnectionRequired,
            )
        }
}

fun selectBestVoice(
    tts: TextToSpeech,
    profile: VoiceProfile,
    preferredVoiceName: String,
    targetLocale: Locale,
): Voice? {
    val voices = runCatching { tts.voices }.getOrNull().orEmpty()
    if (voices.isEmpty()) return null

    // Manual override from user takes priority unless speaking Hindi with an English-only override
    if (preferredVoiceName.isNotBlank()) {
        val exact = voices.firstOrNull { it.name == preferredVoiceName }
        val isHindiTarget = targetLocale.language.equals("hi", ignoreCase = true)
        val exactIsHindi = exact?.locale?.language?.equals("hi", ignoreCase = true) == true
        if (exact != null && (!isHindiTarget || exactIsHindi)) {
            return exact
        }
    }

    if (profile == VoiceProfile.SYSTEM_DEFAULT) {
        return voices.firstOrNull {
            it.locale?.language?.equals(targetLocale.language, ignoreCase = true) == true &&
                !it.isNetworkConnectionRequired
        }
    }

    val desiredGender = profile.gender
    val targetLang = targetLocale.language.lowercase(Locale.ROOT)
    val targetCountry = targetLocale.country.lowercase(Locale.ROOT)

    fun score(voice: Voice): Int {
        val vLang = voice.locale?.language?.lowercase(Locale.ROOT).orEmpty()
        val vCountry = voice.locale?.country?.lowercase(Locale.ROOT).orEmpty()
        val gender = detectVoiceGender(voice)

        var points = 0
        // Language match is highest priority
        points += when {
            vLang == targetLang && vCountry == targetCountry -> 400
            vLang == targetLang -> 320
            vLang == "en" && targetLang != "hi" -> 120
            else -> 0
        }
        // Gender match is next highest priority
        points += when {
            desiredGender == VoiceGender.MALE && gender == VoiceGender.MALE -> 500
            desiredGender == VoiceGender.MALE && gender == VoiceGender.ANY -> 150
            desiredGender == VoiceGender.MALE && gender == VoiceGender.FEMALE -> -200
            desiredGender == VoiceGender.FEMALE && gender == VoiceGender.FEMALE -> 500
            desiredGender == VoiceGender.FEMALE && gender == VoiceGender.ANY -> 150
            desiredGender == VoiceGender.FEMALE && gender == VoiceGender.MALE -> -200
            else -> 0
        }
        // Prefer local (zero-latency, offline-ready) and high-quality voices
        if (!voice.isNetworkConnectionRequired) points += 60
        points += (voice.quality / 10).coerceAtMost(50)
        // Prefer crisp British / Indian / US English accents for Jarvis Deep male persona
        if (profile == VoiceProfile.JARVIS_MALE && vLang == "en") {
            points += when (vCountry) {
                "gb" -> 25
                "in" -> 18
                "us" -> 15
                else -> 0
            }
        }
        return points
    }

    val best = voices.maxByOrNull(::score) ?: return null
    return if (score(best) > 0) best else null
}
