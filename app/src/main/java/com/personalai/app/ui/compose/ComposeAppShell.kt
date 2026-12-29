package com.personalai.app

import com.personalai.app.agent.workspace.WorkspaceArtifact

import androidx.activity.compose.BackHandler
import android.widget.TextView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.toArgb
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
import io.noties.markwon.Markwon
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
internal fun PersonalAiComposeTheme(lightTheme: Boolean, content: @Composable () -> Unit) {
    val scheme = if (lightTheme) lightColorScheme(
        primary = Color(0xFF445DAB), onPrimary = Color.White,
        background = Color(0xFFF7F8FA), surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFEDEFF4),
        onBackground = Color(0xFF171A20), onSurface = Color(0xFF171A20),
        onSurfaceVariant = Color(0xFF616A78), outline = Color(0xFFE0E3E8)
    ) else darkColorScheme(
        primary = Color(0xFFB9C8FF), onPrimary = Color(0xFF10141D),
        background = Color(0xFF101216), surface = Color(0xFF171A20),
        surfaceVariant = Color(0xFF222630), onBackground = Color(0xFFF0F2F6),
        onSurface = Color(0xFFF0F2F6), onSurfaceVariant = Color(0xFFA5ADBA),
        outline = Color(0xFF303640)
    )
    MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PersonalAiApp(
    page: AppPage, title: String, modelSummary: String,
    chats: List<AppDb.Conversation>, providers: List<ApiConfig>, activeProviderId: String,
    memoryItems: List<AppDb.Memory>, memoryRecallEnabled: Boolean, automaticMemoryEnabled: Boolean,
    semanticMemoryEnabled: Boolean, embeddingModelInstalled: Boolean, memoryStatus: String,
    modelDownloadProgress: Int, conversationId: String, messages: List<UiMessage>,
    isPreparing: Boolean, isPreparingForVisibleConversation: Boolean,
    isGenerating: Boolean, isStreaming: Boolean, streamText: String,
    statusText: String, inlineError: String, drawerOpen: Boolean, lightTheme: Boolean,
    onDrawerChange: (Boolean) -> Unit, onPageChange: (AppPage) -> Unit,
    onNewChat: () -> Unit, onOpenConversation: (String) -> Unit, onSend: (String) -> Boolean,
    onStop: () -> Unit, onCopyMessage: (String) -> Unit,
    onRegenerateMessage: (Long) -> Unit, onEditMessage: (Long, String) -> Unit,
    onOpenProviders: () -> Unit,
    onSaveSettings: (String, String, String, Boolean, Boolean) -> Unit,
    termuxStatus: String, termuxTesting: Boolean,
    onTestTermux: () -> Unit, onInstallTermux: () -> Unit,
    onEditProvider: (ApiConfig?) -> Unit, onActivateProvider: (ApiConfig) -> Unit,
    onTestProvider: (ProviderDraft) -> Unit, onTestProviderConfig: (ApiConfig) -> Unit,
    onDeleteProvider: (ApiConfig) -> Unit,
    onAddMemory: () -> Unit, onEditMemory: (AppDb.Memory) -> Unit,
    onPinMemory: (AppDb.Memory) -> Unit, onDeleteMemory: (AppDb.Memory) -> Unit,
    onMemoryRecallChange: (Boolean) -> Unit, onAutomaticSaveChange: (Boolean) -> Unit,
    onSemanticChange: (Boolean) -> Unit, onInstallModel: () -> Unit, onRemoveModel: () -> Unit,
    onExportMemory: () -> Unit, onImportMemory: () -> Unit, onClearMemory: () -> Unit,
    onConversationAction: (String, AppDb.Conversation) -> Unit,
    onShareConversation: (AppDb.Conversation) -> Unit,
    onSearchResult: (AppDb.SearchResult) -> Unit, onSearchQuery: (String) -> List<AppDb.SearchResult>,
    scrollTargetMessageId: Long, onSearchTargetConsumed: () -> Unit,
    onRefreshMemoryStatus: () -> Unit,
    artifacts: List<WorkspaceArtifact>, selectedArtifactPath: String,
    selectedArtifactContent: String, artifactStatus: String,
    onRefreshArtifacts: () -> Unit, onNewArtifact: () -> Unit,
    onOpenArtifact: (String) -> Unit, onSaveArtifact: (String, String) -> Unit,
    onDeleteArtifact: (String) -> Unit,
    terminalOutput: String, terminalWorkingDirectory: String, terminalBusy: Boolean,
    onRunTerminalCommand: (String, String) -> Unit, onClearTerminalOutput: () -> Unit,
    providerDraft: ProviderDraft?, onDismissProvider: () -> Unit, onSaveProvider: (ProviderDraft) -> Unit,
    onTestProviderDraft: (ProviderDraft) -> Unit, providerToDelete: ApiConfig?,
    onDismissDeleteProvider: () -> Unit, onConfirmDeleteProvider: () -> Unit,
    memoryEditorOpen: Boolean, memoryToEdit: AppDb.Memory?, onDismissMemoryEditor: () -> Unit,
    onSaveMemoryEditor: (String, String) -> Unit, clearMemoryConfirm: Boolean,
    onDismissClearMemory: () -> Unit, onConfirmClearMemory: () -> Unit,
    semanticSuggestionOpen: Boolean, semanticSuggestionMessage: String,
    onDismissSemanticSuggestion: () -> Unit, onAcceptSemanticSuggestion: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val drawerState = rememberDrawerState(if (drawerOpen) DrawerValue.Open else DrawerValue.Closed)
    LaunchedEffect(drawerOpen) {
        if (drawerOpen && !drawerState.isOpen) drawerState.open()
        if (!drawerOpen && drawerState.isOpen) drawerState.close()
    }
    LaunchedEffect(drawerState.isOpen) {
        if (!drawerState.isOpen && drawerOpen) onDrawerChange(false)
    }
    BackHandler(enabled = drawerState.isOpen || page != AppPage.Chat) {
        if (drawerState.isOpen) onDrawerChange(false) else onPageChange(AppPage.Chat)
    }
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.widthIn(max = 340.dp).fillMaxHeight(),
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                DrawerContent(
                    page = page, chats = chats, conversationId = conversationId,
                    assistantName = title, modelSummary = modelSummary,
                    onNewChat = onNewChat, onOpenConversation = onOpenConversation,
                    onPageChange = onPageChange
                )
            }
        }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            if (page == AppPage.Chat) Text(
                                modelSummary, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (page == AppPage.Chat) onDrawerChange(true) else onPageChange(AppPage.Chat)
                        }) {
                            Icon(if (page == AppPage.Chat) Icons.Default.Menu else Icons.Default.ArrowBack,
                                contentDescription = if (page == AppPage.Chat) "Open navigation" else "Back")
                        }
                    },
                    actions = {
                        if (page == AppPage.Chat) {
                            IconButton(onClick = onNewChat) { Icon(Icons.Default.Add, "New chat") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (page == AppPage.Chat) {
                    ChatComposer(
                        value = draft, onValueChange = { draft = it },
                        assistantName = title,
                        busy = isPreparing || isGenerating,
                        onSend = {
                            val text = draft.trim()
                            if (text.isNotEmpty() && onSend(text)) draft = ""
                        },
                        onStop = onStop
                    )
                }
            }
        ) { padding ->
            when (page) {
                AppPage.Chat -> ChatPage(
                    messages = messages, isStreaming = isStreaming, streamText = streamText,
                    isPreparing = isPreparingForVisibleConversation,
                    assistantName = title, statusText = statusText, inlineError = inlineError,
                    scrollTargetMessageId = scrollTargetMessageId,
                    onSearchTargetConsumed = onSearchTargetConsumed,
                    onPrompt = { prompt -> onSend(prompt) }, onCopyMessage = onCopyMessage,
                    onRegenerateMessage = onRegenerateMessage, onEditMessage = onEditMessage,
                    modifier = Modifier.padding(padding)
                )
                AppPage.Conversations -> ConversationsPage(
                    chats, conversationId, onOpenConversation, onConversationAction,
                    onSearchResult, onSearchQuery = { query -> onSearchQuery(query) },
                    onShareConversation = onShareConversation, modifier = Modifier.padding(padding)
                )
                AppPage.Memory -> MemoryPage(
                    memories = memoryItems, recall = memoryRecallEnabled, automatic = automaticMemoryEnabled,
                    semantic = semanticMemoryEnabled, modelInstalled = embeddingModelInstalled,
                    statusText = memoryStatus, downloadProgress = modelDownloadProgress, onAdd = onAddMemory,
                    onEdit = onEditMemory, onPin = onPinMemory, onDelete = onDeleteMemory,
                    onRecall = onMemoryRecallChange, onAutoSave = onAutomaticSaveChange,
                    onSemantic = onSemanticChange, onInstall = onInstallModel,
                    onRemove = onRemoveModel, onExport = onExportMemory, onImport = onImportMemory,
                    onClear = onClearMemory, onRefreshStatus = onRefreshMemoryStatus,
                    modifier = Modifier.padding(padding)
                )
                AppPage.Providers -> ProvidersPage(
                    providers = providers, activeId = activeProviderId, onAdd = { onEditProvider(null) },
                    onEdit = onEditProvider, onActivate = onActivateProvider,
                    onTest = onTestProviderConfig, onDelete = onDeleteProvider,
                    modifier = Modifier.padding(padding)
                )
                AppPage.Artifacts -> ArtifactsPage(
                    files = artifacts, selectedPath = selectedArtifactPath,
                    selectedContent = selectedArtifactContent, status = artifactStatus,
                    onRefresh = onRefreshArtifacts, onNew = onNewArtifact,
                    onOpen = onOpenArtifact, onSave = onSaveArtifact, onDelete = onDeleteArtifact,
                    modifier = Modifier.padding(padding)
                )
                AppPage.Terminal -> TerminalPage(
                    output = terminalOutput, workingDirectory = terminalWorkingDirectory,
                    busy = terminalBusy, onRun = onRunTerminalCommand,
                    onClear = onClearTerminalOutput, modifier = Modifier.padding(padding)
                )
                AppPage.Settings -> SettingsPage(
                    onSave = onSaveSettings, onProviders = onOpenProviders,
                    onMemory = { onPageChange(AppPage.Memory) },
                    lightTheme = lightTheme,
                    termuxStatus = termuxStatus, termuxTesting = termuxTesting,
                    onTestTermux = onTestTermux, onInstallTermux = onInstallTermux,
                    modifier = Modifier.padding(padding)
                )
            }
        }
        if (providerDraft != null) ProviderEditorDialog(providerDraft, onDismissProvider, onSaveProvider, onTestProviderDraft)
        if (providerToDelete != null) AlertDialog(
            onDismissRequest = onDismissDeleteProvider,
            title = { Text("Delete provider?") },
            text = { Text("Remove " + (providerToDelete.name ?: "this provider") + " and its saved API token from this device?") },
            confirmButton = { TextButton(onClick = onConfirmDeleteProvider) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = onDismissDeleteProvider) { Text("Cancel") } }
        )
        if (memoryEditorOpen) MemoryEditorDialog(memoryToEdit, onDismissMemoryEditor, onSaveMemoryEditor)
        if (clearMemoryConfirm) AlertDialog(
            onDismissRequest = onDismissClearMemory,
            title = { Text("Clear all personal memory?") },
            text = { Text("This removes saved facts and conversation summaries. Your chat messages remain intact.") },
            confirmButton = { TextButton(onClick = onConfirmClearMemory) { Text("Clear", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = onDismissClearMemory) { Text("Cancel") } }
        )
        if (semanticSuggestionOpen) AlertDialog(
            onDismissRequest = onDismissSemanticSuggestion,
            title = { Text("Enable semantic memory?") },
            text = { Text("This question may benefit from finding related past details. Download a small embedding model (about 23 MB) that runs locally on this phone?\n\n" + semanticSuggestionMessage.take(180)) },
            confirmButton = { TextButton(onClick = onAcceptSemanticSuggestion) { Text("Download model") } },
            dismissButton = { TextButton(onClick = onDismissSemanticSuggestion) { Text("Not now") } }
        )
    }
}

@Composable
private fun DrawerContent(
    page: AppPage, chats: List<AppDb.Conversation>, conversationId: String,
    assistantName: String, modelSummary: String, onNewChat: () -> Unit, onOpenConversation: (String) -> Unit,
    onPageChange: (AppPage) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)) {
                Text("✦", Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = MaterialTheme.colorScheme.primary, fontSize = 22.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(assistantName, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text("On-device conversation history", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
        FilledTonalButton(onClick = onNewChat, modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("New chat", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(12.dp))
        DrawerItem("Search chats", Icons.Default.Search, page == AppPage.Conversations) { onPageChange(AppPage.Conversations) }
        DrawerItem("Memory", Icons.Default.Memory, page == AppPage.Memory) { onPageChange(AppPage.Memory) }
        DrawerItem("Artifacts & Canvas", Icons.Default.FolderOpen, page == AppPage.Artifacts) { onPageChange(AppPage.Artifacts) }
        DrawerItem("Terminal", Icons.Default.Terminal, page == AppPage.Terminal) { onPageChange(AppPage.Terminal) }
        DrawerItem("Model providers", Icons.Default.Tune, page == AppPage.Providers) { onPageChange(AppPage.Providers) }
        DrawerItem("Settings", Icons.Default.Settings, page == AppPage.Settings) { onPageChange(AppPage.Settings) }
        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        Text("RECENT", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 12.dp, bottom = 8.dp))
        val recent = chats.filter { !it.archived }.take(12)
        if (recent.isEmpty()) {
            Text("Your conversations will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp))
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(recent, key = { it.id }) { chat ->
                    NavigationDrawerItem(
                        label = { Text(chat.title.ifBlank { "New conversation" }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp) },
                        selected = chat.id == conversationId,
                        onClick = { onOpenConversation(chat.id) },
                        icon = { Icon(Icons.Default.ChatBubbleOutline, null, modifier = Modifier.size(17.dp)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 42.dp)
                    )
                }
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 16.dp)
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Active model", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(modelSummary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun DrawerItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label, fontSize = 14.sp) }, selected = selected, onClick = onClick,
        icon = { Icon(icon, null, modifier = Modifier.size(19.dp)) },
        shape = RoundedCornerShape(12.dp), modifier = Modifier.padding(vertical = 2.dp).heightIn(min = 44.dp)
    )
}

@Composable
internal fun ChatPage(
    messages: List<UiMessage>, isStreaming: Boolean, streamText: String,
    isPreparing: Boolean, assistantName: String = "Personal AI",
    statusText: String, inlineError: String,
    onPrompt: (String) -> Unit, onCopyMessage: (String) -> Unit,
    onRegenerateMessage: (Long) -> Unit, onEditMessage: (Long, String) -> Unit,
    scrollTargetMessageId: Long, onSearchTargetConsumed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var skipNextAutoScroll by remember { mutableStateOf(false) }
    LaunchedEffect(
        messages.size, streamText, scrollTargetMessageId,
        isStreaming, isPreparing, inlineError, statusText
    ) {
        if (scrollTargetMessageId > 0L) {
            val index = messages.indexOfFirst { it.id == scrollTargetMessageId }
            if (index >= 0) {
                skipNextAutoScroll = true
                listState.animateScrollToItem(index)
            }
            onSearchTargetConsumed()
        } else if (skipNextAutoScroll) {
            skipNextAutoScroll = false
        } else {
            val layout = listState.layoutInfo
            val lastVisibleIndex = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            val wasNearBottom = layout.totalItemsCount == 0 ||
                lastVisibleIndex >= layout.totalItemsCount - 2
            val trailingItems =
                (if (isStreaming || isPreparing) 1 else 0) +
                (if (inlineError.isNotBlank()) 1 else 0) +
                (if (statusText.isNotBlank()) 1 else 0)
            val lastItemIndex = (messages.size + trailingItems - 1).coerceAtLeast(0)
            val hasListContent = messages.isNotEmpty() || isStreaming || isPreparing ||
                inlineError.isNotBlank() || statusText.isNotBlank()
            if (wasNearBottom && hasListContent) {
                listState.animateScrollToItem(lastItemIndex)
            }
        }
    }
    if (messages.isEmpty() && !isStreaming && !isPreparing) {
        Column(
            modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text("✦", Modifier.padding(horizontal = 19.dp, vertical = 13.dp), color = MaterialTheme.colorScheme.primary, fontSize = 30.sp)
            }
            Spacer(Modifier.height(20.dp))
            Text("What can I help with?", fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text("Your history is saved locally; prompts are sent to your selected provider.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            Spacer(Modifier.height(28.dp))
            listOf("Explain a difficult concept simply", "Help me write or improve something", "Brainstorm ideas for a project").forEach { prompt ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onPrompt(prompt) }
                ) {
                    Text(prompt, Modifier.padding(horizontal = 15.dp, vertical = 13.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    } else {
        LazyColumn(
            state = listState, modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            items(messages, key = { it.id }) { message ->
                MessageRow(message, assistantName, onCopyMessage, onRegenerateMessage, onEditMessage)
            }
            if (isStreaming) {
                item(key = "streaming-assistant") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(assistantName, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        if (streamText.isBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Thinking…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            }
                        } else {
                            MarkdownContent(streamText)
                        }
                    }
                }
            } else if (isPreparing) {
                item(key = "preparing") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Preparing context…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                }
            }
            if (inlineError.isNotBlank()) item(key = "inline-error") {
                Text(inlineError, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
            if (statusText.isNotBlank()) item(key = "status") {
                Text(statusText, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun MessageRow(
    message: UiMessage,
    assistantName: String,
    onCopy: (String) -> Unit,
    onRegenerate: (Long) -> Unit,
    onEdit: (Long, String) -> Unit
) {
    if (message.role == "user") {
        var menuOpen by remember { mutableStateOf(false) }
        var editOpen by remember { mutableStateOf(false) }
        var editedText by remember(message.id) { mutableStateOf(message.content) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.MoreVert, "Message actions", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Copy") }, onClick = { menuOpen = false; onCopy(message.content) })
                    DropdownMenuItem(text = { Text("Edit and resend") }, onClick = { menuOpen = false; editOpen = true })
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
                modifier = Modifier.widthIn(max = 330.dp)
            ) {
                SelectionContainer {
                    Text(message.content, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), fontSize = 15.sp, lineHeight = 22.sp)
                }
            }
        }
        if (editOpen) AlertDialog(
            onDismissRequest = { editOpen = false },
            title = { Text("Edit message") },
            text = {
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 6
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = editedText.trim()
                    if (value.isNotEmpty()) onEdit(message.id, value)
                    editOpen = false
                }) { Text("Resend") }
            },
            dismissButton = { TextButton(onClick = { editOpen = false }) { Text("Cancel") } }
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(assistantName, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            MarkdownContent(message.content)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onCopy(message.content) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)) {
                    Text("Copy", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { onRegenerate(message.id) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)) {
                    Text("Regenerate", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ChatComposer(
    value: String, onValueChange: (String) -> Unit, assistantName: String,
    busy: Boolean, onSend: () -> Unit, onStop: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(25.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f))
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                    TextField(
                        value = value, onValueChange = onValueChange,
                        placeholder = { Text("Message $assistantName…", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 1, maxLines = 5,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("History saved locally", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                        Spacer(Modifier.weight(1f))
                        if (busy) {
                            FilledIconButton(onClick = onStop, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.Stop, "Stop generation")
                            }
                        } else {
                            FilledIconButton(
                                onClick = onSend, enabled = value.isNotBlank(),
                                modifier = Modifier.size(40.dp)
                            ) { Icon(Icons.Default.Send, "Send message") }
                        }
                    }
                }
            }
            Text("AI can make mistakes. Check important information.", Modifier.fillMaxWidth().padding(top = 5.dp), color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f), fontSize = 10.sp)
        }
    }
}



@Composable
internal fun MarkdownContent(markdownText: String, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val textColor = MaterialTheme.colorScheme.onBackground
    val backgroundColor = MaterialTheme.colorScheme.background
    val isLight = backgroundColor.red + backgroundColor.green + backgroundColor.blue > 1.5f
    val markwon = remember(context, isLight) { MarkdownRendererFactory.create(context, isLight) }
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { viewContext ->
            TextView(viewContext).apply {
                textSize = 15f
                setTextColor(textColor.toArgb())
                setLineSpacing(3f, 1.08f)
                setTextIsSelectable(true)
                includeFontPadding = false
            }
        },
        update = { textView ->
            textView.setTextColor(textColor.toArgb())
            markwon.setMarkdown(textView, markdownText)
        }
    )
}
