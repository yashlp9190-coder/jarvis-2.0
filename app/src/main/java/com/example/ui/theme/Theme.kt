package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    OBSIDIAN("Obsidian Dark"),
    MIDNIGHT("Midnight Core"),
    TACTICAL_LIGHT("Tactical Light"),
}

enum class AccentPreset(val label: String, val darkColor: Color, val lightColor: Color) {
    CYAN("Arc Cyan", ArcCyan, ArcCyanDark),
    BLUE("Telemetry Blue", TelemetryBlue, TelemetryBlueDark),
    EMERALD("Signal Emerald", EmeraldLive, EmeraldLiveDark),
    AMBER("Amber Pulse", AmberSpec, AmberSpecDark),
}

val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

private fun obsidianScheme(accent: AccentPreset): ColorScheme = darkColorScheme(
    primary = accent.darkColor,
    onPrimary = Color(0xFF04131B),
    primaryContainer = accent.darkColor.copy(alpha = 0.16f),
    onPrimaryContainer = accent.darkColor,
    secondary = TelemetryBlue,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = TelemetryBlue.copy(alpha = 0.16f),
    onSecondaryContainer = Color(0xFFBFDBFE),
    tertiary = EmeraldLive,
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = EmeraldLive.copy(alpha = 0.16f),
    onTertiaryContainer = Color(0xFF6EE7B7),
    background = ObsidianCanvas,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = Color(0xFF05080D),
    surfaceContainerLow = Color(0xFF0B111C),
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceElevated,
    surfaceContainerHighest = ObsidianSurfaceHigh,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder.copy(alpha = 0.55f),
    error = CrimsonAlert,
    onError = Color(0xFFFFFFFF),
    errorContainer = CrimsonAlert.copy(alpha = 0.16f),
    onErrorContainer = Color(0xFFFCA5A5),
)

private fun midnightScheme(accent: AccentPreset): ColorScheme = obsidianScheme(accent).copy(
    background = Color(0xFF050814),
    surface = Color(0xFF0B1024),
    surfaceVariant = Color(0xFF131B36),
    surfaceContainer = Color(0xFF0B1024),
    surfaceContainerHigh = Color(0xFF131B36),
    surfaceContainerHighest = Color(0xFF1C274C),
    outline = Color(0xFF283764),
)

private fun tacticalLightScheme(accent: AccentPreset): ColorScheme = lightColorScheme(
    primary = accent.lightColor,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = accent.lightColor.copy(alpha = 0.12f),
    onPrimaryContainer = accent.lightColor,
    secondary = TelemetryBlueDark,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = TelemetryBlueDark.copy(alpha = 0.12f),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = EmeraldLiveDark,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = EmeraldLiveDark.copy(alpha = 0.12f),
    onTertiaryContainer = Color(0xFF065F46),
    background = TacticalCanvas,
    onBackground = TacticalTextPrimary,
    surface = TacticalSurface,
    onSurface = TacticalTextPrimary,
    surfaceVariant = TacticalSurfaceElevated,
    onSurfaceVariant = TacticalTextSecondary,
    surfaceContainerLowest = TacticalSurface,
    surfaceContainerLow = Color(0xFFF8FAFE),
    surfaceContainer = TacticalSurface,
    surfaceContainerHigh = TacticalSurfaceElevated,
    surfaceContainerHighest = TacticalSurfaceHigh,
    outline = TacticalBorder,
    outlineVariant = TacticalBorder.copy(alpha = 0.65f),
    error = CrimsonAlertDark,
    onError = Color(0xFFFFFFFF),
    errorContainer = CrimsonAlertDark.copy(alpha = 0.12f),
    onErrorContainer = Color(0xFF991B1B),
)

@Composable
fun JarvisTheme(
    themeMode: ThemeMode = ThemeMode.OBSIDIAN,
    accentPreset: AccentPreset = AccentPreset.CYAN,
    largeText: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeMode) {
        ThemeMode.OBSIDIAN -> obsidianScheme(accentPreset)
        ThemeMode.MIDNIGHT -> midnightScheme(accentPreset)
        ThemeMode.TACTICAL_LIGHT -> tacticalLightScheme(accentPreset)
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildJarvisTypography(largeText),
        shapes = JarvisShapes,
        content = content,
    )
}
