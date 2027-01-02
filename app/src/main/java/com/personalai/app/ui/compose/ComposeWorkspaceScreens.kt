package com.personalai.app

import com.personalai.app.agent.workspace.WorkspaceArtifact

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.util.Date

@Composable
internal fun ArtifactsPage(
    files: List<WorkspaceArtifact>,
    selectedPath: String,
    selectedContent: String,
    status: String,
    onRefresh: () -> Unit,
    onNew: () -> Unit,
    onOpen: (String) -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var draftPath by remember(selectedPath) { mutableStateOf(selectedPath) }
    var draftContent by remember(selectedPath, selectedContent) { mutableStateOf(selectedContent) }
    var preview by remember { mutableStateOf(false) }
    var deleteConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(selectedPath) { preview = selectedPath.isNotBlank() }
    val extension = draftPath.substringAfterLast('.', "").lowercase()
    val language = when (extension) {
        "kt" -> "kotlin"
        "kts" -> "kotlin"
        "java" -> "java"
        "js", "mjs" -> "javascript"
        "ts", "tsx" -> "typescript"
        "jsx" -> "jsx"
        "py" -> "python"
        "json" -> "json"
        "html", "htm" -> "html"
        "css" -> "css"
        "xml" -> "xml"
        "sql" -> "sql"
        "sh", "bash" -> "bash"
        "yml", "yaml" -> "yaml"
        "md", "markdown" -> "markdown"
        else -> "text"
    }
    val markdownFile = extension == "md" || extension == "markdown"

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Workspace files", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text("Browse files created by Nimble. Open a file from its chat reply to edit it in Canvas.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, "Refresh artifacts") }
            IconButton(onClick = { onNew(); preview = false }) { Icon(Icons.Default.Add, "New artifact") }
        }
        Spacer(Modifier.height(12.dp))
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.FolderOpen, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Workspace files", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    Text("${files.size} files", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
                Spacer(Modifier.height(8.dp))
                if (files.isEmpty()) {
                    Text("No files yet. Ask Nimble to create a document, code file, or project in its workspace.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(files, key = { it.path }) { file ->
                            val selected = file.path == selectedPath
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().clickable { onOpen(file.path) }
                            ) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (file.extension in setOf("kt", "java", "py", "js", "ts", "html", "css", "json", "xml")) Icons.Default.Code else Icons.Default.Description,
                                        null, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(9.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(file.name, maxLines = 1, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                                        Text(file.path, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                    }
                                    Text(formatBytes(file.sizeBytes), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Canvas", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(Modifier.weight(1f))
            Text("Edit and preview", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = draftPath,
            onValueChange = { draftPath = it },
            label = { Text("Artifact path") },
            placeholder = { Text("notes/plan.md") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = !preview,
                onClick = { preview = false },
                label = { Text("Edit") },
                leadingIcon = { Icon(Icons.Default.Code, null, modifier = Modifier.size(16.dp)) }
            )
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = preview,
                onClick = { preview = true },
                enabled = draftPath.isNotBlank(),
                label = { Text("Preview") },
                leadingIcon = { Icon(Icons.Default.Description, null, modifier = Modifier.size(16.dp)) }
            )
            Spacer(Modifier.weight(1f))
            if (selectedPath.isNotBlank()) {
                IconButton(onClick = { deleteConfirm = true }) {
                    Icon(Icons.Default.Delete, "Delete artifact", tint = MaterialTheme.colorScheme.error)
                }
            }
            Button(
                onClick = { onSave(draftPath.trim(), draftContent) },
                enabled = draftPath.isNotBlank() && !preview
            ) {
                Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save")
            }
        }
        Spacer(Modifier.height(8.dp))
        if (preview) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 250.dp)
            ) {
                Column(Modifier.padding(12.dp)) {
                    if (markdownFile) {
                        MarkdownContent(draftContent)
                    } else if (extension in setOf("kt", "kts", "java", "js", "mjs", "ts", "tsx", "jsx", "py", "json", "html", "htm", "css", "xml", "sql", "sh", "bash", "yml", "yaml")) {
                        MarkdownContent("```$language\n$draftContent\n```")
                    } else {
                        SelectionContainer {
                            Text(draftContent.ifBlank { "This artifact is empty." }, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = draftContent,
                onValueChange = { draftContent = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp),
                placeholder = { Text("Write or edit your artifact…") },
                minLines = 12,
                maxLines = 24,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, lineHeight = 18.sp),
                colors = OutlinedTextFieldDefaults.colors()
            )
            Text("UTF-8 text · maximum 256 KB per file", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
        }
        if (status.isNotBlank()) {
            Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(20.dp))
    }

    if (deleteConfirm) {
        AlertDialog(
            onDismissRequest = { deleteConfirm = false },
            title = { Text("Delete artifact?") },
            text = { Text("Delete $selectedPath from the agent workspace? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { onDelete(selectedPath); deleteConfirm = false }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun TerminalPage(
    output: String,
    workingDirectory: String,
    busy: Boolean,
    onRun: (String, String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    var command by remember { mutableStateOf("") }
    var directory by remember(workingDirectory) { mutableStateOf(workingDirectory) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Terminal", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text("Restricted Android commands · agent workspace only", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            TextButton(onClick = onClear) { Text("Clear") }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = directory,
            onValueChange = { directory = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Working directory") },
            placeholder = { Text(".") },
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 270.dp, max = 420.dp)
        ) {
            SelectionContainer {
                Text(
                    output,
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("help", "pwd", "ls -la").forEach { sample ->
                AssistChip(
                    onClick = { command = sample },
                    label = { Text(sample, fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = command,
            onValueChange = { command = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Command") },
            placeholder = { Text("ls -la") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            trailingIcon = {
                Button(
                    onClick = {
                        val value = command.trim()
                        if (value.isNotEmpty()) {
                            onRun(value, directory.ifBlank { "." })
                            command = ""
                        }
                    },
                    enabled = command.isNotBlank() && !busy
                ) { if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Text("Run") }
            }
        )
        Text(
            "No shell scripts, pipes, redirection, package installs, root access, or paths outside the workspace. Each agent-run command requires your approval.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
        Spacer(Modifier.height(20.dp))
    }
}

private fun formatBytes(size: Long): String = when {
    size < 1024 -> "$size B"
    size < 1024 * 1024 -> "${size / 1024} KB"
    else -> String.format("%.1f MB", size / (1024.0 * 1024.0))
}
