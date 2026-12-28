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
internal fun ProvidersPage(
    providers: List<ApiConfig>, activeId: String, onAdd: () -> Unit,
    onEdit: (ApiConfig?) -> Unit, onActivate: (ApiConfig) -> Unit,
    onTest: (ApiConfig) -> Unit, onDelete: (ApiConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Connect your model", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text("Any compatible chat-completions API", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            FilledTonalButton(onClick = onAdd) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(5.dp)); Text("Add") }
        }
        Text("API credentials are encrypted with Android Keystore and are not stored in plain text.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(bottom = 14.dp))
        if (providers.isEmpty()) EmptyState("No providers connected", "Add an OpenAI-compatible provider to start chatting.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 30.dp)) {
            items(providers, key = { it.id ?: it.name ?: it.baseUrl ?: "provider" }) { config ->
                var menu by remember { mutableStateOf(false) }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Column(Modifier.fillMaxWidth().padding(15.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(config.name ?: "Provider", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(config.model ?: "Model not set", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                Text(config.baseUrl ?: "", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (config.id == activeId) AssistChip(onClick = {}, label = { Text("Active") }, leadingIcon = { Icon(Icons.Default.Check, null, modifier = Modifier.size(15.dp)) })
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Provider actions") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit(config) }, leadingIcon = { Icon(Icons.Default.Edit, null) })
                                    DropdownMenuItem(text = { Text("Test connection") }, onClick = { menu = false; onTest(config) }, leadingIcon = { Icon(Icons.Default.Check, null) })
                                    DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete(config) }, leadingIcon = { Icon(Icons.Default.Delete, null) })
                                }
                            }
                        }
                        if (config.id != activeId) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(onClick = { onActivate(config) }, modifier = Modifier.fillMaxWidth()) { Text("Use this provider") }
                        } else {
                            Text("Used for new chats.", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                        }
                    }
                }
            }
        }
    }
}

