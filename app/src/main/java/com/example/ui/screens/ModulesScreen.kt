package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CapabilitySpec
import com.example.data.FeatureLaunchTarget
import com.example.data.FeatureOverride
import com.example.data.FeatureRegistry
import com.example.data.ImplementationStatus
import com.example.data.TestingStatus
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JarvisCard
import com.example.ui.components.MetricChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.availabilityColor
import com.example.ui.components.implementationColor
import com.example.ui.components.testingColor
import com.example.ui.theme.AmberSpec
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.TelemetryBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModulesScreen(
    capabilities: List<CapabilitySpec>,
    overrides: List<FeatureOverride>,
    onSaveOverride: (String, ImplementationStatus, TestingStatus, String) -> Unit,
    onLaunchTarget: (FeatureLaunchTarget) -> Unit,
) {
    var searchText by remember { mutableStateOf("") }
    var activeModuleNumber by remember { mutableStateOf<Int?>(null) }
    var activeImplFilter by remember { mutableStateOf<ImplementationStatus?>(null) }
    var inspectedSpec by remember { mutableStateOf<CapabilitySpec?>(null) }

    val overrideLookup = remember(overrides) { overrides.associateBy { it.featureId } }
    val summaries by remember(capabilities) {
        derivedStateOf { FeatureRegistry.buildModuleSummaries(capabilities) }
    }
    val visibleItems by remember(capabilities, searchText, activeModuleNumber, activeImplFilter) {
        derivedStateOf {
            val needle = searchText.trim().lowercase()
            capabilities.filter { item ->
                val modMatch = activeModuleNumber == null || item.moduleNumber == activeModuleNumber
                val statusMatch = activeImplFilter == null || item.implementationStatus == activeImplFilter
                val textMatch = needle.isEmpty() ||
                    item.id.lowercase().contains(needle) ||
                    item.title.lowercase().contains(needle) ||
                    item.moduleName.lowercase().contains(needle) ||
                    item.description.lowercase().contains(needle)
                modMatch && statusMatch && textMatch
            }
        }
    }

    val liveTotal = remember(capabilities) {
        capabilities.count { it.implementationStatus == ImplementationStatus.IMPLEMENTED }
    }
    val partialTotal = remember(capabilities) {
        capabilities.count { it.implementationStatus == ImplementationStatus.PARTIAL }
    }
    val plannedTotal = remember(capabilities) {
        capabilities.count { it.implementationStatus == ImplementationStatus.PLANNED }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 820.dp)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        SectionHeader(
            title = "Capability Registry",
            subtitle = "${capabilities.size} unique specs across 20 modules",
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricChip("IMPLEMENTED", "$liveTotal", EmeraldLive, Modifier.weight(1f))
            MetricChip("PARTIAL", "$partialTotal", TelemetryBlue, Modifier.weight(1f))
            MetricChip("PLANNED", "$plannedTotal", AmberSpec, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            placeholder = { Text("Search by ID, title, or module...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchText.isNotEmpty()) {
                    IconButton(onClick = { searchText = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("modules_search_input"),
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = activeImplFilter == null,
                onClick = { activeImplFilter = null },
                label = { Text("All (${capabilities.size})") },
            )
            ImplementationStatus.entries.forEach { state ->
                val count = capabilities.count { it.implementationStatus == state }
                FilterChip(
                    selected = activeImplFilter == state,
                    onClick = { activeImplFilter = if (activeImplFilter == state) null else state },
                    label = { Text("${state.label} ($count)") },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = activeModuleNumber == null,
                onClick = { activeModuleNumber = null },
                label = { Text("All 20 Modules") },
            )
            summaries.forEach { summary ->
                FilterChip(
                    selected = activeModuleNumber == summary.moduleNumber,
                    onClick = {
                        activeModuleNumber = if (activeModuleNumber == summary.moduleNumber) null else summary.moduleNumber
                    },
                    label = { Text("M${summary.moduleNumber} · ${summary.moduleName.take(16)}") },
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        if (visibleItems.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.Search,
                title = "No matching specifications",
                subtitle = "Adjust the search term or clear active filters.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (activeModuleNumber != null) {
                    val summary = summaries.firstOrNull { it.moduleNumber == activeModuleNumber }
                    if (summary != null) {
                        item(key = "header_mod_${summary.moduleNumber}") {
                            JarvisCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "Module ${summary.moduleNumber}: ${summary.moduleName}",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${summary.implementedCount} Live · ${summary.partialCount} Partial · ${summary.plannedCount} Planned · ${summary.verifiedCount} Verified",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    val ratio = (summary.implementedCount + summary.partialCount * 0.5f) / summary.totalCount.coerceAtLeast(1)
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                    )
                                }
                            }
                        }
                    }
                }

                items(visibleItems, key = { it.id }) { spec ->
                    RegistryRowCard(
                        spec = spec,
                        onClick = { inspectedSpec = spec },
                    )
                }
            }
        }
    }

    val openSpec = inspectedSpec
    if (openSpec != null) {
        ModalBottomSheet(
            onDismissRequest = { inspectedSpec = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            RegistryDetailSheet(
                spec = openSpec,
                savedNote = overrideLookup[openSpec.id]?.notes.orEmpty(),
                onSave = { impl, test, note ->
                    onSaveOverride(openSpec.id, impl, test, note)
                    inspectedSpec = null
                },
                onLaunch = {
                    inspectedSpec = null
                    onLaunchTarget(openSpec.launchTarget)
                },
            )
        }
    }
}

@Composable
private fun RegistryRowCard(
    spec: CapabilitySpec,
    onClick: () -> Unit,
) {
    JarvisCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("capability_card_${spec.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${spec.id} · M${spec.moduleNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(spec.availability.label.uppercase(), availabilityColor(spec.availability))
                    StatusPill(spec.implementationStatus.label.uppercase(), implementationColor(spec.implementationStatus))
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = spec.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = spec.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Perm: ${spec.permissions}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StatusPill(spec.testingStatus.label.uppercase(), testingColor(spec.testingStatus))
            }
        }
    }
}

@Composable
private fun RegistryDetailSheet(
    spec: CapabilitySpec,
    savedNote: String,
    onSave: (ImplementationStatus, TestingStatus, String) -> Unit,
    onLaunch: () -> Unit,
) {
    var implChoice by remember(spec.id) { mutableStateOf(spec.implementationStatus) }
    var testChoice by remember(spec.id) { mutableStateOf(spec.testingStatus) }
    var noteText by remember(spec.id) { mutableStateOf(savedNote) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(spec.id, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            StatusPill(spec.availability.label.uppercase(), availabilityColor(spec.availability))
        }
        Text(spec.title, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Module ${spec.moduleNumber}: ${spec.moduleName}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(spec.description, style = MaterialTheme.typography.bodyMedium)

        HorizontalDivider()
        SpecMetaLine("Required Permissions", spec.permissions)
        SpecMetaLine("Dependencies", spec.dependencies)
        SpecMetaLine("Mode", spec.availability.label)

        if (spec.launchTarget != FeatureLaunchTarget.NONE) {
            Button(
                onClick = onLaunch,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("launch_capability_tool_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Launch, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Linked Feature")
            }
        }

        HorizontalDivider()
        Text("Implementation Status", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ImplementationStatus.entries.forEach { status ->
                FilterChip(
                    selected = implChoice == status,
                    onClick = { implChoice = status },
                    label = { Text(status.label) },
                )
            }
        }

        Text("Testing Status", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TestingStatus.entries.forEach { status ->
                FilterChip(
                    selected = testChoice == status,
                    onClick = { testChoice = status },
                    label = { Text(status.label) },
                )
            }
        }

        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it.take(500) },
            label = { Text("Verification / Roadmap Notes") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            onClick = { onSave(implChoice, testChoice, noteText) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_capability_override_button"),
        ) {
            Text("Save Status Override")
        }
    }
}

@Composable
private fun SpecMetaLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
