package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExpirationOption
import com.example.data.MemoryCategory
import com.example.data.MemoryItem
import com.example.data.StreamUiState
import com.example.ui.DataUiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JarvisCard
import com.example.ui.components.MetricChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSpec
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.TelemetryBlue

@Composable
fun MemoryScreen(
    memoriesState: DataUiState<List<MemoryItem>>,
    duplicateTitles: Set<String>,
    integrityChecksum: String,
    semanticSearchState: StreamUiState,
    onAddMemory: (String, String, String, String, Int, String, String) -> Unit,
    onUpdateMemory: (String, String, String, String, String, Int, String, String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onSemanticSearch: (String) -> Unit,
    onBuildExport: (Boolean) -> String,
) {
    val context = LocalContext.current
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var semanticQuery by remember { mutableStateOf("") }
    var showDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryItem?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }

    val memories = (memoriesState as? DataUiState.Success)?.data.orEmpty()
    val filtered by remember(memories, categoryFilter) {
        derivedStateOf {
            if (categoryFilter == null) memories
            else memories.filter { it.category == categoryFilter }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingMemory = null
                    showDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_memory_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(id = R.string.cd_add_memory))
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
                title = "Unified Memory",
                subtitle = "Shared context · SHA-256 checksum verified",
                trailing = {
                    IconButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier.testTag("export_memories_button"),
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = stringResource(id = R.string.cd_export_memories),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricChip("ENTRIES", "${memories.size}", TelemetryBlue, Modifier.weight(1f))
                MetricChip("DUPES", "${duplicateTitles.size}", if (duplicateTitles.isNotEmpty()) AmberSpec else EmeraldLive, Modifier.weight(1f))
                MetricChip("CHECKSUM", integrityChecksum, EmeraldLive, Modifier.weight(1.2f))
            }

            Spacer(modifier = Modifier.height(10.dp))
            // Semantic AI search bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = semanticQuery,
                    onValueChange = { semanticQuery = it },
                    placeholder = { Text("Search memories by meaning...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("semantic_memory_search_input"),
                )
                Button(
                    onClick = { onSemanticSearch(semanticQuery) },
                    enabled = semanticQuery.isNotBlank() && semanticSearchState !is StreamUiState.Loading,
                    modifier = Modifier.testTag("run_semantic_search_button"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            // Semantic search result banner
            when (semanticSearchState) {
                is StreamUiState.Loading -> {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Searching memory graph...", style = MaterialTheme.typography.bodySmall)
                    }
                }
                is StreamUiState.Success -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    JarvisCard(modifier = Modifier.fillMaxWidth(), borderColor = MaterialTheme.colorScheme.primary) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            StatusPill("AI SEMANTIC MATCH", MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(semanticSearchState.text, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is StreamUiState.Error -> {
                    Text(
                        semanticSearchState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
                else -> Unit
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = categoryFilter == null,
                    onClick = { categoryFilter = null },
                    label = { Text("All") },
                )
                MemoryCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat.label,
                        onClick = { categoryFilter = if (categoryFilter == cat.label) null else cat.label },
                        label = { Text(cat.label) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            when (memoriesState) {
                is DataUiState.Loading -> {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Syncing Unified Memory...")
                    }
                }
                is DataUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            memoriesState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                is DataUiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Memory,
                            title = "No memories saved yet",
                            subtitle = "Tap + to add knowledge, decisions, or project context — or save replies directly from Command & Vision.",
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filtered, key = { it.id }) { mem ->
                                val isDup = duplicateTitles.contains(mem.title.trim().lowercase())
                                JarvisCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                StatusPill(mem.category.uppercase(), TelemetryBlue)
                                                StatusPill("P${mem.importance}", if (mem.importance >= 4) AmberSpec else EmeraldLive)
                                                if (isDup) StatusPill("DUPLICATE TITLE", AmberSpec)
                                            }
                                            Row {
                                                IconButton(onClick = {
                                                    editingMemory = mem
                                                    showDialog = true
                                                }) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit memory", modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete memory", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                        Text(mem.title, style = MaterialTheme.typography.titleMedium)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            mem.content,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = listOfNotNull(
                                                    mem.topic.takeIf { it.isNotBlank() }?.let { "#$it" },
                                                    mem.sourceRef.takeIf { it.isNotBlank() }?.let { "src:$it" },
                                                ).joinToString(" · ").ifBlank { "No topic tag" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = "Keep: ${mem.expirationLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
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

    if (showDialog) {
        val current = editingMemory
        MemoryEditorDialog(
            initial = current,
            onDismiss = { showDialog = false },
            onSave = { title, content, cat, topic, imp, src, exp ->
                if (current == null) {
                    onAddMemory(title, content, cat, topic, imp, src, exp)
                } else {
                    onUpdateMemory(current.id, title, content, cat, topic, imp, src, exp)
                }
                showDialog = false
            },
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Export Unified Memory") },
            text = {
                Text("Choose an export format to share via Android Share Sheet. SHA-256 prefix: $integrityChecksum")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val payload = onBuildExport(true)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Jarvis AI Memories (JSON)")
                            putExtra(Intent.EXTRA_TEXT, payload)
                        }
                        context.startActivity(Intent.createChooser(intent, "Export Memories JSON"))
                        showExportDialog = false
                    },
                ) {
                    Text("JSON")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        val payload = onBuildExport(false)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Jarvis AI Memories (Markdown)")
                            putExtra(Intent.EXTRA_TEXT, payload)
                        }
                        context.startActivity(Intent.createChooser(intent, "Export Memories Markdown"))
                        showExportDialog = false
                    },
                ) {
                    Text("Markdown")
                }
            },
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    initial: MemoryItem?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Int, String, String) -> Unit,
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember(initial) { mutableStateOf(initial?.content.orEmpty()) }
    var category by remember(initial) { mutableStateOf(initial?.category ?: MemoryCategory.Personal.label) }
    var topic by remember(initial) { mutableStateOf(initial?.topic.orEmpty()) }
    var importance by remember(initial) { mutableIntStateOf(initial?.importance?.toInt() ?: 3) }
    var sourceRef by remember(initial) { mutableStateOf(initial?.sourceRef.orEmpty()) }
    var expiration by remember(initial) { mutableStateOf(initial?.expirationLabel ?: ExpirationOption.Never.label) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Memory" else "Edit Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(4000) },
                    label = { Text("Content") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat.label,
                            onClick = { category = cat.label },
                            label = { Text(cat.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it.take(60) },
                    label = { Text("Topic tag (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = sourceRef,
                    onValueChange = { sourceRef = it.take(160) },
                    label = { Text("Source ref (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Importance: P$importance", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = importance.toFloat(),
                    onValueChange = { importance = it.toInt().coerceIn(1, 5) },
                    valueRange = 1f..5f,
                    steps = 3,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ExpirationOption.entries.forEach { exp ->
                        FilterChip(
                            selected = expiration == exp.label,
                            onClick = { expiration = exp.label },
                            label = { Text(exp.label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, content, category, topic, importance, sourceRef, expiration) },
                enabled = title.isNotBlank() && content.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
