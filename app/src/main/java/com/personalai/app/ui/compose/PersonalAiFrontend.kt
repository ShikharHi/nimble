package com.personalai.app.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF111318)
private val Panel = Color(0xFF1A1D23)
private val Elevated = Color(0xFF242832)
private val Stroke = Color(0xFF303540)
private val Ink = Color(0xFFF3F4F6)
private val SecondaryInk = Color(0xFFA5ACB8)
private val Accent = Color(0xFFB8C7FF)

enum class AppDestination { Chat, Conversations, Memory, Providers, Settings }

data class ChatItem(val id: String, val title: String, val user: String, val assistant: String)

@Composable
fun PersonalAiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Night, surface = Panel, surfaceVariant = Elevated,
            primary = Accent, onPrimary = Night, onBackground = Ink,
            onSurface = Ink, onSurfaceVariant = SecondaryInk,
            outline = Stroke
        ),
        content = content
    )
}

/** Responsive Compose-first app shell. State and actions are passed in from the app's existing controllers. */
@Composable
fun PersonalAiFrontend(
    messages: List<ChatItem>,
    activeModel: String,
    onSend: (String) -> Unit,
    onNewChat: () -> Unit,
    onDestination: (AppDestination) -> Unit,
    onMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf(AppDestination.Chat) }
    PersonalAiTheme {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = Night,
            topBar = {
                Row(
                    Modifier.fillMaxWidth().height(56.dp).background(Night).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onMenu) { Icon(Icons.Default.Menu, "Open navigation", tint = Ink) }
                    Column(Modifier.weight(1f)) {
                        Text("Personal AI", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(activeModel.ifBlank { "Choose a model in Providers" }, color = SecondaryInk, fontSize = 11.sp, maxLines = 1)
                    }
                    IconButton(onClick = { destination = AppDestination.Settings; onDestination(destination) }) {
                        Icon(Icons.Default.Settings, "Settings", tint = SecondaryInk)
                    }
                }
            },
            bottomBar = {
                if (destination == AppDestination.Chat) {
                    Column(Modifier.fillMaxWidth().background(Night).navigationBarsPadding().imePadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Surface(color = Panel, shape = RoundedCornerShape(26.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Stroke)) {
                            Column(Modifier.padding(10.dp)) {
                                TextField(
                                    value = draft, onValueChange = { draft = it },
                                    placeholder = { Text("Message your AI", color = SecondaryInk) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                                        focusedTextColor = Ink, unfocusedTextColor = Ink, cursorColor = Accent
                                    ),
                                    minLines = 1, maxLines = 5
                                )
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {}) { Icon(Icons.Default.AttachFile, "Attach", tint = SecondaryInk) }
                                    IconButton(onClick = {}) { Icon(Icons.Default.Mic, "Voice input", tint = SecondaryInk) }
                                    Spacer(Modifier.weight(1f))
                                    FilledIconButton(
                                        onClick = { val text = draft.trim(); if (text.isNotEmpty()) { onSend(text); draft = "" } },
                                        enabled = draft.isNotBlank(),
                                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Accent, contentColor = Night),
                                        modifier = Modifier.size(40.dp)
                                    ) { Icon(Icons.Default.Send, "Send") }
                                }
                            }
                        }
                        Text("AI can make mistakes. Check important information.", Modifier.fillMaxWidth().padding(top = 6.dp), color = SecondaryInk, fontSize = 10.sp)
                    }
                }
            }
        ) { padding ->
            when (destination) {
                AppDestination.Chat -> ChatContent(messages, Modifier.padding(padding))
                AppDestination.Conversations -> SimplePage("Your conversations", "Search and return to recent chats", Icons.Default.History, Modifier.padding(padding))
                AppDestination.Memory -> SimplePage("Memory", "Your saved facts and preferences", Icons.Default.Memory, Modifier.padding(padding))
                AppDestination.Providers -> SimplePage("Model providers", "Connect an OpenAI-compatible model", Icons.Default.Tune, Modifier.padding(padding))
                AppDestination.Settings -> SimplePage("Settings", "Appearance, privacy and app preferences", Icons.Default.Settings, Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun ChatContent(messages: List<ChatItem>, modifier: Modifier = Modifier) {
    if (messages.isEmpty()) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(58.dp).background(Elevated, CircleShape), contentAlignment = Alignment.Center) {
                    Text("✦", color = Accent, fontSize = 28.sp)
                }
                Spacer(Modifier.height(18.dp))
                Text("What can I help with?", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Ask a question, explore an idea, or get something done.", color = SecondaryInk, fontSize = 13.sp)
            }
        }
    } else {
        LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            items(messages, key = { it.id }) { message ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(color = Elevated, shape = RoundedCornerShape(20.dp)) {
                            Text(message.user, Modifier.widthIn(max = 300.dp).padding(horizontal = 16.dp, vertical = 12.dp), color = Ink, fontSize = 15.sp)
                        }
                    }
                    Text(message.assistant, Modifier.fillMaxWidth().padding(horizontal = 2.dp), color = Ink, fontSize = 15.sp, lineHeight = 23.sp)
                }
            }
        }
    }
}

@Composable
private fun SimplePage(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 24.dp)) {
        Text(title, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = SecondaryInk, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 24.dp))
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Stroke)) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = Accent, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(14.dp))
                Text("This screen is ready to connect to the existing data and controllers.", color = SecondaryInk, fontSize = 13.sp)
            }
        }
    }
}
