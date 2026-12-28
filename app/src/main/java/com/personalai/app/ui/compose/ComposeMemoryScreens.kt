package com.personalai.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable
internal fun MemoryPage(
    memories: List<AppDb.Memory>, recall: Boolean, automatic: Boolean,
    semantic: Boolean, modelInstalled: Boolean, statusText: String, downloadProgress: Int,
    onAdd: () -> Unit, onEdit: (AppDb.Memory) -> Unit,
    onPin: (AppDb.Memory) -> Unit, onDelete: (AppDb.Memory) -> Unit,
    onRecall: (Boolean) -> Unit, onAutoSave: (Boolean) -> Unit,
    onSemantic: (Boolean) -> Unit, onInstall: () -> Unit, onRemove: () -> Unit,
    onExport: () -> Unit, onImport: () -> Unit, onClear: () -> Unit,
    onRefreshStatus: () -> Unit, modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    val categories = listOf("All") + memories.map { it.category }.distinct()
    val filtered = memories.filter {
        it.content.contains(query, ignoreCase = true) ||
            it.category.contains(query, ignoreCase = true)
    }
    val shown = filtered.filter { category == "All" || it.category == category }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp)
    ) {
        item(key = "memory-header") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Your personal context", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Saved securely on this device",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
                FilledTonalButton(onClick = onAdd) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }
        item(key = "memory-search") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search memories") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = RoundedCornerShape(14.dp)
            )
        }
        item(key = "memory-categories") {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat, fontSize = 11.sp) }
                    )
                }
            }
        }
        if (shown.isEmpty()) {
            item(key = "memory-empty") {
                if (memories.isEmpty() && query.isBlank()) {
                    EmptyState(
                        "No saved memories",
                        "Add a fact or preference you want the assistant to remember."
                    )
                } else {
                    EmptyState(
                        "No matching memories",
                        "Try a different search or choose another category."
                    )
                }
            }
        } else {
            items(shown, key = { "memory-${it.id}" }) { memory ->
                MemoryCard(memory, onEdit, onPin, onDelete)
            }
        }
        item(key = "memory-settings") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Column(Modifier.padding(14.dp)) {
                    FormSection("Memory settings")
                    SettingSwitch(
                        "Use personal memory",
                        "Recall relevant facts in new responses.",
                        recall,
                        onRecall
                    )
                    SettingSwitch(
                        "Automatically save useful details",
                        "Extract memories in the background after chats.",
                        automatic,
                        onAutoSave
                    )
                    SettingSwitch(
                        "Semantic retrieval",
                        "Find related memories by meaning with a local model.",
                        semantic,
                        onSemantic
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (modelInstalled) "Local embedding model installed"
                                else "Local embedding model not installed",
                                fontSize = 12.sp
                            )
                            Text(
                                if (modelInstalled) "Runs on this phone; no cloud embedding API."
                                else "Optional download · about 23 MB",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp
                            )
                        }
                        TextButton(onClick = if (modelInstalled) onRemove else onInstall) {
                            Text(if (modelInstalled) "Remove" else "Install")
                        }
                    }
                    if (downloadProgress >= 0) {
                        LinearProgressIndicator(
                            progress = { downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Downloading local model · $downloadProgress%",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            statusText.ifBlank { "Memory processing runs in the background." },
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                        TextButton(onClick = onRefreshStatus) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Refresh")
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = onExport) { Text("Export") }
                        TextButton(onClick = onImport) { Text("Import") }
                        TextButton(
                            onClick = onClear,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) { Text("Clear all") }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryCard(
    memory: AppDb.Memory,
    onEdit: (AppDb.Memory) -> Unit,
    onPin: (AppDb.Memory) -> Unit,
    onDelete: (AppDb.Memory) -> Unit
) {
    var confirmDelete by remember(memory.id) { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    memory.category,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onPin(memory) }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Default.PushPin,
                        contentDescription = if (memory.pinned) "Unpin memory" else "Pin memory",
                        tint = if (memory.pinned) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = { onEdit(memory) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit memory", modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = { confirmDelete = true }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete memory",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Text(memory.content, fontSize = 14.sp, lineHeight = 21.sp)
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this memory?") },
            text = { Text("This saved fact will be removed from your personal memory.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(memory)
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}
