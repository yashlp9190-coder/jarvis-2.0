package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FeatureAvailability
import com.example.data.ImplementationStatus
import com.example.data.TestingStatus
import com.example.ui.theme.AmberSpec
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.TelemetryBlue
import kotlin.math.sin

@Composable
fun JarvisCard(
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp,
    ) {
        content()
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

fun implementationColor(status: ImplementationStatus): Color = when (status) {
    ImplementationStatus.IMPLEMENTED -> EmeraldLive
    ImplementationStatus.PARTIAL -> TelemetryBlue
    ImplementationStatus.PLANNED -> AmberSpec
}

fun testingColor(status: TestingStatus): Color = when (status) {
    TestingStatus.VERIFIED -> EmeraldLive
    TestingStatus.IN_TESTING -> TelemetryBlue
    TestingStatus.NOT_TESTED -> Color(0xFF8193AD)
}

fun availabilityColor(availability: FeatureAvailability): Color = when (availability) {
    FeatureAvailability.OFFLINE -> EmeraldLive
    FeatureAvailability.HYBRID -> TelemetryBlue
    FeatureAvailability.ONLINE -> Color(0xFF22D3EE)
}

@Composable
fun NeuralCoreOrb(
    active: Boolean,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val infinite = rememberInfiniteTransition(label = "core_orb")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 2400 else 8500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rotation",
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 650 else 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) / 2f

        // Soft outer glow ring
        drawCircle(
            color = accentColor.copy(alpha = if (active) 0.22f * pulse else 0.10f),
            radius = radius * pulse,
            center = center,
        )

        // Outer rotating arc segments
        val strokeOuter = radius * 0.11f
        val outerInset = strokeOuter
        val outerSize = Size(size.width - outerInset * 2, size.height - outerInset * 2)
        drawArc(
            color = accentColor.copy(alpha = 0.85f),
            startAngle = angle,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(outerInset, outerInset),
            size = outerSize,
            style = Stroke(width = strokeOuter, cap = StrokeCap.Round),
        )
        drawArc(
            color = TelemetryBlue.copy(alpha = 0.7f),
            startAngle = angle + 180f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = Offset(outerInset, outerInset),
            size = outerSize,
            style = Stroke(width = strokeOuter, cap = StrokeCap.Round),
        )

        // Inner counter-rotating ring
        val innerInset = radius * 0.40f
        val innerSize = Size(size.width - innerInset * 2, size.height - innerInset * 2)
        drawArc(
            color = accentColor.copy(alpha = 0.65f),
            startAngle = -angle * 1.3f,
            sweepAngle = 190f,
            useCenter = false,
            topLeft = Offset(innerInset, innerInset),
            size = innerSize,
            style = Stroke(width = strokeOuter * 0.75f, cap = StrokeCap.Round),
        )

        // Core dot
        drawCircle(
            color = accentColor,
            radius = radius * (if (active) 0.24f * pulse else 0.18f),
            center = center,
        )
    }
}

@Composable
fun VoiceWaveformVisualizer(
    isActive: Boolean,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
) {
    val infinite = rememberInfiniteTransition(label = "waveform")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Canvas(modifier = modifier) {
        val barCount = 24
        val gap = size.width / (barCount * 2f)
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val midY = size.height / 2f
        val normalizedRms = (rmsLevel / 10f).coerceIn(0.15f, 1.0f)

        for (i in 0 until barCount) {
            val wave = ((sin(phase + i * 0.55f) + 1f) / 2f)
            val heightFraction = if (isActive) {
                (0.18f + wave * 0.78f * normalizedRms).coerceIn(0.12f, 0.96f)
            } else {
                0.10f + (wave * 0.08f)
            }
            val barH = size.height * heightFraction
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = if (isActive) barColor.copy(alpha = 0.45f + wave * 0.55f) else barColor.copy(alpha = 0.28f),
                topLeft = Offset(x, midY - barH / 2f),
                size = Size(barWidth.coerceAtLeast(3f), barH),
                cornerRadius = CornerRadius(4f, 4f),
            )
        }
    }
}

@Composable
fun MetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.10f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    JarvisCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

fun severityColor(severity: String): Color = when (severity) {
    "ALERT" -> CrimsonAlert
    "WARNING" -> AmberSpec
    else -> TelemetryBlue
}
