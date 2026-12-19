package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.StreamUiState
import com.example.data.WorkflowItem
import com.example.data.WorkflowStatus
import com.example.ui.DataUiState
import com.example.ui.SimulationState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JarvisCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSpec
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.TelemetryBlue

private data class WorkflowTemplate(
    val name: String,
    val description: String,
    val trigger: String,
    val steps: List<String>,
)

private val starterTemplates = listOf(
    WorkflowTemplate(
        name = "Morning Executive Briefing",
        description = "Read telemetry, gather high-priority memories, and synthesize daily focus.",
        trigger = "Daily 08:00",
        steps = listOf("Capture battery & network status", "Collect P4-P5 memories", "Draft Smart Daily Briefing"),
    ),
    WorkflowTemplate(
        name = "Security Permission Audit",
        description = "Review runtime grants and append a verification record to Audit Log.",
        trigger = "Weekly Sunday",
        steps = listOf("Scan runtime permissions", "Verify Privacy-First flag", "Record audit log summary"),
    ),
    WorkflowTemplate(
        name = "Evening Learning Review",
        description = "Summarize study memories and generate a short practice quiz.",
        trigger = "Daily 20:00",
        steps = listOf("Load Learning category memories", "Identify weak concepts", "Queue 3 quiz questions"),
    ),
)

@Composable
fun EngineScreen(
    workflowsState: DataUiState<List<WorkflowItem>>,
    builderState: StreamUiState,
    simulationState: SimulationState?,
    onAddWorkflow: (String, String, String, List<String>, Boolean, Int) -> Unit,
    onGenerateWorkflow: (String) -> Unit,
    onResetBuilder: () -> Unit,
    onToggleStatus: (WorkflowItem) -> Unit,
    onDeleteWorkflow: (String) -> Unit,
    onSimulate: (WorkflowItem) -> Unit,
    onApproveSimulation: () -> Unit,
    onEmergencyStop: () -> Unit,
    onDismissSimulation: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var aiRequest by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val workflows = (workflowsState as? DataUiState.Success)?.data.orEmpty()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_workflow_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(id = R.string.cd_add_workflow))
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .padding(bottom = innerPadding.calculateBottomPadding())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            SectionHeader(
                title = "Automation Engine",
                subtitle = "Simulation, approval checkpoints & Emergency Stop",
                trailing = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = stringResource(id = R.string.cd_settings),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Natural-Language Workflow Creator (JRV-316)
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
                        Text("AI Workflow Builder", style = MaterialTheme.typography.titleSmall)
                        StatusPill("JRV-316 · JSON", TelemetryBlue)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = aiRequest,
                            onValueChange = { aiRequest = it },
                            placeholder = { Text("Describe a routine in plain English...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_workflow_input"),
                        )
                        Button(
                            onClick = {
                                val req = aiRequest
                                aiRequest = ""
                                onGenerateWorkflow(req)
                            },
                            enabled = aiRequest.isNotBlank() && builderState !is StreamUiState.Loading,
                            modifier = Modifier.testTag("generate_workflow_button"),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                    when (builderState) {
                        is StreamUiState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generating structured workflow blueprint...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is StreamUiState.Success -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(builderState.text, style = MaterialTheme.typography.bodySmall, color = EmeraldLive, modifier = Modifier.weight(1f))
                                TextButton(onClick = onResetBuilder) { Text("OK") }
                            }
                        }
                        is StreamUiState.Error -> {
                            Text(builderState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        else -> Unit
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Starter Templates", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                starterTemplates.forEach { tpl ->
                    OutlinedButton(
                        onClick = {
                            onAddWorkflow(tpl.name, tpl.description, tpl.trigger, tpl.steps, true, 1)
                        },
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(tpl.name.take(20))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            when (workflowsState) {
                is DataUiState.Loading -> {
                    Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Loading workflows...")
                    }
                }
                is DataUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(workflowsState.message, modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
                is DataUiState.Success -> {
                    if (workflows.isEmpty()) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Bolt,
                            title = "No workflows yet",
                            subtitle = "Generate one with AI above, tap a starter template, or press + to build manually.",
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(workflows, key = { it.id }) { wf ->
                                val statusColor = when (wf.status) {
                                    WorkflowStatus.ACTIVE.name -> EmeraldLive
                                    WorkflowStatus.PAUSED.name -> AmberSpec
                                    else -> TelemetryBlue
                                }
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
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                StatusPill(wf.status, statusColor)
                                                if (wf.requiresApproval) StatusPill("APPROVAL GATE", AmberSpec)
                                            }
                                            Text(
                                                text = "Runs: ${wf.runCount}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(wf.name, style = MaterialTheme.typography.titleMedium)
                                        if (wf.description.isNotBlank()) {
                                            Text(
                                                wf.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = "Trigger: ${wf.trigger} · Retries: ${wf.retryLimit}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        wf.steps.forEachIndexed { idx, step ->
                                            Text(
                                                text = "${idx + 1}. $step",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        if (wf.lastRunResult.isNotBlank()) {
                                            Text(
                                                text = "Last: ${wf.lastRunResult}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Button(
                                                onClick = { onSimulate(wf) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("simulate_workflow_${wf.id}"),
                                            ) {
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Simulate")
                                            }
                                            IconButton(onClick = { onToggleStatus(wf) }) {
                                                Icon(
                                                    if (wf.status == WorkflowStatus.ACTIVE.name) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = "Pause or resume workflow",
                                                )
                                            }
                                            IconButton(onClick = { onDeleteWorkflow(wf.id) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete workflow")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateWorkflowDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, desc, trigger, steps, approval, retries ->
                onAddWorkflow(name, desc, trigger, steps, approval, retries)
                showCreateDialog = false
            },
        )
    }

    val sim = simulationState
    if (sim != null) {
        AlertDialog(
            onDismissRequest = { if (!sim.running) onDismissSimulation() },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(sim.workflowName, style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        text = when {
                            sim.halted -> "STOPPED"
                            sim.completed -> "VERIFIED"
                            sim.awaitingApproval -> "APPROVAL"
                            else -> "DRY-RUN"
                        },
                        color = when {
                            sim.halted -> CrimsonAlert
                            sim.completed -> EmeraldLive
                            sim.awaitingApproval -> AmberSpec
                            else -> TelemetryBlue
                        },
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sim.steps.forEachIndexed { idx, step ->
                        val done = sim.completed || (sim.currentStepIndex > idx)
                        val active = sim.running && sim.currentStepIndex == idx
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = when {
                                    done -> EmeraldLive
                                    active -> TelemetryBlue
                                    else -> MaterialTheme.colorScheme.outline
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${idx + 1}. $step",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            sim.log.takeLast(5).forEach { line ->
                                Text(line, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                when {
                    sim.awaitingApproval -> Button(
                        onClick = onApproveSimulation,
                        modifier = Modifier.testTag("approve_simulation_button"),
                    ) { Text("Approve & Run") }
                    sim.running -> Button(
                        onClick = onEmergencyStop,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                        modifier = Modifier.testTag("emergency_stop_button"),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Emergency Stop")
                    }
                    else -> Button(onClick = onDismissSimulation) { Text("Close") }
                }
            },
            dismissButton = {
                if (sim.awaitingApproval) {
                    TextButton(onClick = onDismissSimulation) { Text("Cancel") }
                }
            },
        )
    }
}

@Composable
private fun CreateWorkflowDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, List<String>, Boolean, Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("Manual") }
    var stepsRaw by remember { mutableStateOf("Inspect prerequisites\nRun primary check\nVerify outcome") }
    var approval by remember { mutableStateOf(true) }
    var retries by remember { mutableIntStateOf(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Workflow") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Workflow Name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(500) },
                    label = { Text("Description") },
                    maxLines = 2,
                )
                OutlinedTextField(
                    value = trigger,
                    onValueChange = { trigger = it.take(120) },
                    label = { Text("Trigger") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = stepsRaw,
                    onValueChange = { stepsRaw = it },
                    label = { Text("Steps (one per line, max 12)") },
                    minLines = 3,
                    maxLines = 5,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Manual Approval Gate", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = approval, onCheckedChange = { approval = it })
                }
                Text("Retry limit: $retries", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = retries.toFloat(),
                    onValueChange = { retries = it.toInt().coerceIn(0, 5) },
                    valueRange = 0f..5f,
                    steps = 4,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val steps = stepsRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(12)
                    onSave(name, description, trigger, steps, approval, retries)
                },
                enabled = name.isNotBlank() && trigger.isNotBlank(),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
