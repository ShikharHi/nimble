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
internal fun ConversationsPage(
    chats: List<AppDb.Conversation>,
    currentId: String,
    onOpen: (String) -> Unit,
    onAction: (String, AppDb.Conversation) -> Unit,
    onSearchResult: (AppDb.SearchResult) -> Unit,
    onSearchQuery: (String) -> List<AppDb.SearchResult>,
    onShareConversation: (AppDb.Conversation) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    val results = remember(query) {
        if (query.isBlank()) emptyList() else onSearchQuery(query)
    }
    val filtered = chats.filter { chat ->
        when (filter) {
            "Active" -> !chat.archived
            "Archived" -> chat.archived
            "Pinned" -> chat.pinned
            else -> true
        }
    }.filter { chat ->
        query.isBlank() || chat.title.orEmpty().contains(query, ignoreCase = true)
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            singleLine = true,
            placeholder = { Text("Search chats and messages") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            shape = RoundedCornerShape(16.dp)
        )
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            listOf("All", "Active", "Pinned", "Archived").forEach { option ->
                FilterChip(
                    selected = filter == option,
                    onClick = { filter = option },
                    label = { Text(option, fontSize = 12.sp) }
                )
            }
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(7.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (query.isNotBlank()) {
                items(results, key = { result -> "result-" + result.messageId }) { result ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().clickable { onSearchResult(result) }
                    ) {
                        Column(Modifier.padding(13.dp)) {
                            Text(
                                result.conversationTitle ?: "Conversation",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                result.content,
                                fontSize = 13.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            items(filtered, key = { it.id }) { item ->
                ConversationCard(
                    item = item,
                    selected = item.id == currentId,
                    onOpen = { onOpen(item.id) },
                    onAction = onAction,
                    onShare = { onShareConversation(item) }
                )
            }
            if (filtered.isEmpty() && results.isEmpty()) {
                item {
                    EmptyState(
                        "No conversations found",
                        "Start a new chat and it will appear here."
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationCard(
    item: AppDb.Conversation, selected: Boolean,
    onOpen: () -> Unit, onAction: (String, AppDb.Conversation) -> Unit,
    onShare: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var newTitle by remember(item.id) { mutableStateOf(item.title ?: "") }
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(start = 14.dp, end = 5.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ChatBubbleOutline, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title.ifBlank { "New conversation" }, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (item.archived) "Archived" else if (item.pinned) "Pinned · recent" else "Conversation", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Conversation actions") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(if (item.pinned) "Unpin" else "Pin") }, onClick = { menu = false; onAction("pin", item) }, leadingIcon = { Icon(Icons.Default.PushPin, null) })
                    DropdownMenuItem(text = { Text("Share as Markdown") }, onClick = { menu = false; onShare() }, leadingIcon = { Icon(Icons.Default.Share, null) })
                    DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; renaming = true }, leadingIcon = { Icon(Icons.Default.Edit, null) })
                    DropdownMenuItem(text = { Text(if (item.archived) "Unarchive" else "Archive") }, onClick = { menu = false; onAction(if (item.archived) "unarchive" else "archive", item) }, leadingIcon = { Icon(Icons.Default.Archive, null) })
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; confirmDelete = true }, leadingIcon = { Icon(Icons.Default.Delete, null) })
                }
            }
        }
    }
    if (renaming) AlertDialog(
        onDismissRequest = { renaming = false }, title = { Text("Rename conversation") },
        text = { OutlinedTextField(newTitle, { newTitle = it }, singleLine = true, label = { Text("Title") }) },
        confirmButton = { TextButton(onClick = { if (newTitle.isNotBlank()) onAction("rename:" + newTitle.trim(), item); renaming = false }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } }
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false }, title = { Text("Delete conversation?") },
        text = { Text("This permanently deletes this conversation and its messages.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; onAction("delete", item) }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
    )
}

