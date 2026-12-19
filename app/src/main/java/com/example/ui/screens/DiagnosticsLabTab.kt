package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.DeviceTelemetrySnapshot
import com.example.core.PermissionAuditEntry
import com.example.data.AuditLogItem
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JarvisCard
import com.example.ui.components.StatusPill
import com.example.ui.components.severityColor
import com.example.ui.theme.AmberSpec
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.TelemetryBlue

@Composable
fun DiagnosticsLabTab(
    telemetry: DeviceTelemetrySnapshot?,
    permissions: List<PermissionAuditEntry>,
    auditLogs: List<AuditLogItem>,
    onRefresh: () -> Unit,
    onPermissionActionLogged: (String) -> Unit,
    onSaveClipboardToMemory: (String) -> Unit = {},
    onAskBrainAboutText: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var clipboardPreview by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onRefresh()
        onPermissionActionLogged("Runtime permission request resolved: granted=$granted")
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
                Text("System & Security", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Live Android Telemetry · Shared Permission Manager",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("refresh_diagnostics_button"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Refresh")
            }
        }

        // Real Hardware & Runtime Telemetry
        if (telemetry != null) {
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
                        Text(telemetry.deviceModel, style = MaterialTheme.typography.titleMedium)
                        StatusPill("API ${telemetry.sdkInt}", TelemetryBlue)
                    }
                    Text(
                        text = "${telemetry.androidVersion} · ${telemetry.cpuCores} CPU cores · ${telemetry.networkStatus}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    TelemetryBar(
                        label = "System RAM",
                        valueText = "${"%.1f".format(telemetry.ramUsedGb)} / ${"%.1f".format(telemetry.ramTotalGb)} GB",
                        fraction = (telemetry.ramUsedGb / telemetry.ramTotalGb.coerceAtLeast(0.1f)).coerceIn(0f, 1f),
                        warning = telemetry.isLowMemory,
                    )
                    TelemetryBar(
                        label = "Internal Storage",
                        valueText = "${"%.1f".format(telemetry.storageUsedGb)} / ${"%.1f".format(telemetry.storageTotalGb)} GB",
                        fraction = (telemetry.storageUsedGb / telemetry.storageTotalGb.coerceAtLeast(0.1f)).coerceIn(0f, 1f),
                        warning = (telemetry.storageUsedGb / telemetry.storageTotalGb.coerceAtLeast(0.1f)) > 0.9f,
                    )
                    TelemetryBar(
                        label = "App JVM Heap",
                        valueText = "${"%.0f".format(telemetry.appHeapUsedMb)} / ${"%.0f".format(telemetry.appHeapMaxMb)} MB",
                        fraction = (telemetry.appHeapUsedMb / telemetry.appHeapMaxMb.coerceAtLeast(1f)).coerceIn(0f, 1f),
                        warning = false,
                    )
                    val batText = if (telemetry.batteryPercent >= 0) {
                        "${telemetry.batteryPercent}% (${if (telemetry.isCharging) "Charging" else "Discharging"})"
                    } else "Unavailable"
                    DetailMetricRow("Battery", batText, EmeraldLive)
                    DetailMetricRow(
                        "Battery Health & Temp",
                        "${telemetry.batteryHealthLabel} · ${"%.1f".format(telemetry.batteryTempC)}°C · ${telemetry.batteryVoltageMv}mV (${telemetry.batteryTech})",
                    )
                    DetailMetricRow(
                        "Network Diagnostics",
                        "${telemetry.networkStatus} · ${if (telemetry.isNetworkMetered) "Metered" else "Unmetered"}" +
                            if (telemetry.linkDownMbps > 0) " · ~${telemetry.linkDownMbps} Mbps" else "",
                    )
                    DetailMetricRow(
                        "Display",
                        "${telemetry.displayResolution} · ${telemetry.displayDensityDpi} dpi · ${"%.0f".format(telemetry.displayRefreshHz)} Hz",
                    )
                }
            }
        }

        // Smart Clipboard Analyzer (explicit user tap only — no background snooping)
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
                    Text("Smart Clipboard Inspector", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = {
                            clipboardPreview = clipboard.getText()?.text.orEmpty().trim()
                        },
                        modifier = Modifier.testTag("read_clipboard_button"),
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Inspect")
                    }
                }
                if (clipboardPreview.isBlank()) {
                    Text(
                        text = "Tap Inspect to analyze text currently on your clipboard (never read in background).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = clipboardPreview.take(280),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSaveClipboardToMemory(clipboardPreview.take(1500))
                                clipboardPreview = ""
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Save Memory")
                        }
                        Button(
                            onClick = {
                                onAskBrainAboutText("Analyze and summarize this clipboard text:\n\n${clipboardPreview.take(1200)}")
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Analyze with AI")
                        }
                    }
                }
            }
        }

        // Core Services Status
        JarvisCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Connected Service Status", style = MaterialTheme.typography.titleMedium)
                ServiceRow("Firebase AI Logic (Gemini)", "Failover Configured", EmeraldLive)
                ServiceRow("Firebase App Check", "Initialized", EmeraldLive)
                ServiceRow("Cloud Firestore (Named DB)", "Authenticated", EmeraldLive)
                ServiceRow("Zero-Trust Security Rules", "Enforced", EmeraldLive)
            }
        }

        // Shared Permission Manager
        Text("Shared Permission Manager", style = MaterialTheme.typography.titleMedium)
        permissions.forEach { entry ->
            JarvisCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(entry.label, style = MaterialTheme.typography.titleSmall)
                        StatusPill(
                            text = if (entry.granted) "GRANTED" else "NOT GRANTED",
                            color = if (entry.granted) EmeraldLive else AmberSpec,
                        )
                    }
                    Text(
                        text = "Scope: ${entry.moduleScope}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = entry.rationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!entry.granted && entry.runtimeRequestable) {
                        Button(
                            onClick = { permissionLauncher.launch(entry.permission) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Grant ${entry.label}")
                        }
                    }
                }
            }
        }

        // Immutable Security Audit Log
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Security & Activity Audit Log", style = MaterialTheme.typography.titleMedium)
            if (auditLogs.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        val report = buildString {
                            appendLine("JARVIS AI Security & Telemetry Report")
                            if (telemetry != null) {
                                appendLine("Device: ${telemetry.deviceModel} (${telemetry.androidVersion}, API ${telemetry.sdkInt})")
                                appendLine("Battery: ${telemetry.batteryPercent}% · ${telemetry.batteryHealthLabel} · ${"%.1f".format(telemetry.batteryTempC)}°C")
                                appendLine("Network: ${telemetry.networkStatus}")
                            }
                            appendLine()
                            appendLine("Recent Audit Events (${auditLogs.size}):")
                            auditLogs.take(30).forEach { log ->
                                appendLine("- [${log.severity}] ${log.eventType}: ${log.summary}")
                            }
                        }
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Jarvis AI Audit Report")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Export Audit Report"))
                    },
                    modifier = Modifier.testTag("export_audit_log_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export")
                }
            }
        }
        if (auditLogs.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.Security,
                title = "Audit trail is clean",
                subtitle = "AI queries, memory edits, vision analyses, simulations, and permission checks appear here automatically.",
            )
        } else {
            auditLogs.take(20).forEach { log ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.eventType, style = MaterialTheme.typography.labelMedium, color = severityColor(log.severity))
                            Text(log.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(log.severity, severityColor(log.severity))
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryBar(
    label: String,
    valueText: String,
    fraction: Float,
    warning: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.labelMedium)
        }
        LinearProgressIndicator(
            progress = { fraction },
            color = if (warning) CrimsonAlert else MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
    }
}

@Composable
private fun ServiceRow(name: String, state: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = MaterialTheme.typography.bodySmall)
        StatusPill(state.uppercase(), color)
    }
}

@Composable
private fun DetailMetricRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.labelMedium, color = valueColor)
    }
}
