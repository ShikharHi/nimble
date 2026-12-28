package com.personalai.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun ProviderEditorDialog(draft: ProviderDraft, onDismiss: () -> Unit, onSave: (ProviderDraft) -> Unit, onTest: (ProviderDraft) -> Unit) {
    var value by remember(draft.id) { mutableStateOf(draft) }
    var advanced by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 740.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text("Provider configuration", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text("OpenAI-compatible chat completions API", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
                DraftField("Provider name", value.name) { value = value.copy(name = it) }
                DraftField("Base API URL", value.baseUrl, hint = "https://api.example.com/v1") { value = value.copy(baseUrl = it) }
                DraftField("Model ID", value.model, hint = "model-name") { value = value.copy(model = it) }
                OutlinedTextField(
                    value.token, onValueChange = { value = value.copy(token = it) },
                    label = { Text("API token") }, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) "Hide advanced settings" else "Advanced settings") }
                if (advanced) {
                    DraftField("System instructions", value.systemPrompt, minLines = 3) { value = value.copy(systemPrompt = it) }
                    DraftField("Custom headers (one per line)", value.headers, minLines = 3) { value = value.copy(headers = it) }
                    DraftField("Temperature", value.temperature) { value = value.copy(temperature = it) }
                    DraftField("Maximum output tokens", value.maxTokens, keyboard = KeyboardType.Number) { value = value.copy(maxTokens = it) }
                    DraftField("Context window (tokens)", value.contextWindow, keyboard = KeyboardType.Number) { value = value.copy(contextWindow = it) }
                    DraftField("Timeout (seconds)", value.timeoutSeconds, keyboard = KeyboardType.Number) { value = value.copy(timeoutSeconds = it) }
                    SettingSwitch("Stream responses", "Show generated text as it arrives.", value.streaming) { value = value.copy(streaming = it) }
                }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    OutlinedButton(onClick = { onTest(value) }, modifier = Modifier.weight(1f)) { Text("Test") }
                    Button(onClick = { onSave(value) }, modifier = Modifier.weight(1f)) { Text("Save") }
                }
            }
        }
    }
}

@Composable
internal fun MemoryEditorDialog(memory: AppDb.Memory?, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var category by remember(memory?.id) { mutableStateOf(memory?.category ?: "Personal") }
    var content by remember(memory?.id) { mutableStateOf(memory?.content ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (memory == null) "Add memory" else "Edit memory") },
        text = {
            Column(
                Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(content, { content = it }, label = { Text("What should be remembered?") }, minLines = 3)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(category.ifBlank { "Other" }, content) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DraftField(label: String, value: String, hint: String = "", minLines: Int = 1, keyboard: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        placeholder = if (hint.isBlank()) null else ({ Text(hint) }),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        minLines = minLines, maxLines = if (minLines > 1) 5 else 1,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard)
    )
}

@Composable
internal fun SettingSwitch(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun SettingsLink(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title, fontSize = 14.sp) },
        supportingContent = { Text(subtitle, fontSize = 11.sp) },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}

@Composable
internal fun FormSection(title: String) {
    Text(title.uppercase(), color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 9.dp))
}

@Composable
internal fun EmptyState(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}
