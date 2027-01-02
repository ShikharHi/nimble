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
import kotlinx.coroutines.launch

@Composable
internal fun PersonalAiComposeTheme(lightTheme: Boolean, content: @Composable () -> Unit) {
    val scheme = if (lightTheme) lightColorScheme(
        primary = Color(0xFF445DAB), onPrimary = Color.White,
        background = Color(0xFFF7F8FA), surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFEDEFF4),
        onBackground = Color(0xFF171A20), onSurface = Color(0xFF171A20),
        onSurfaceVariant = Color(0xFF616A78), outline = Color(0xFFE0E3E8)
    ) else darkColorScheme(
        primary = Color(0xFF2F6FED), onPrimary = Color.White,
        background = Color(0xFF000000), surface = Color(0xFF1B1B1B),
        surfaceVariant = Color(0xFF292929), onBackground = Color(0xFFF4F4F4),
        onSurface = Color(0xFFF4F4F4), onSurfaceVariant = Color(0xFFA6A6A6),
        outline = Color(0xFF343434)
    )
    MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PersonalAiApp(
    page: AppPage, title: String, conversationTitle: String, modelSummary: String,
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
    var canvasVisible by remember { mutableStateOf(false) }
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
                modifier = Modifier.widthIn(max = 300.dp).fillMaxHeight(),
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
                            Text(if (page == AppPage.Chat) conversationTitle.ifBlank { "New conversation" } else title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            IconButton(onClick = {
                                chats.firstOrNull { it.id == conversationId }?.let(onShareConversation)
                            }) { Icon(Icons.Default.Share, "Share conversation") }
                            IconButton(onClick = onNewChat) { Icon(Icons.Default.Edit, "New chat") }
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
                        onStop = onStop,
                        onCreateArtifact = { canvasVisible = true; onNewArtifact() },
                        onBrowseWorkspace = { onPageChange(AppPage.Artifacts) },
                        onOpenTerminal = { onPageChange(AppPage.Terminal) },
                        onOpenMemory = { onPageChange(AppPage.Memory) },
                        onOpenProviders = { onPageChange(AppPage.Providers) }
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
                    onOpenArtifact = { path -> canvasVisible = true; onOpenArtifact(path) },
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
        if (canvasVisible) CanvasEditorDialog(
            path = selectedArtifactPath,
            content = selectedArtifactContent,
            status = artifactStatus,
            onDismiss = { canvasVisible = false },
            onSave = onSaveArtifact,
            onDelete = { artifactPath -> onDeleteArtifact(artifactPath); canvasVisible = false }
        )
    }
}

@Composable
private fun DrawerContent(
    page: AppPage, chats: List<AppDb.Conversation>, conversationId: String,
    assistantName: String, modelSummary: String, onNewChat: () -> Unit, onOpenConversation: (String) -> Unit,
    onPageChange: (AppPage) -> Unit
) {
    var moreExpanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text("✦", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSurface, fontSize = 22.sp)
            }
            Spacer(Modifier.width(12.dp))
            Text(assistantName, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onNewChat)
        ) {
            Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Edit, null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(10.dp))
                Text("New chat", fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(8.dp))
        DrawerItem("Search chats", Icons.Default.Search, page == AppPage.Conversations) {
            onPageChange(AppPage.Conversations)
        }
        HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        Text(
            "Recent",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        val recent = chats.filter { !it.archived }.take(30)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (recent.isEmpty()) {
                item {
                    Text(
                        "Your conversations will appear here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                    )
                }
            } else {
                items(recent, key = { it.id }) { chat ->
                    NavigationDrawerItem(
                        label = {
                            Text(
                                chat.title.ifBlank { "New conversation" },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 14.sp
                            )
                        },
                        selected = chat.id == conversationId,
                        onClick = { onOpenConversation(chat.id) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 42.dp)
                    )
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 10.dp, bottom = 6.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box {
                TextButton(onClick = { moreExpanded = true }) {
                    Icon(Icons.Default.GridView, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("More", fontSize = 14.sp)
                }
                DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Memory") },
                        leadingIcon = { Icon(Icons.Default.Memory, null) },
                        onClick = { moreExpanded = false; onPageChange(AppPage.Memory) }
                    )
                    DropdownMenuItem(
                        text = { Text("Model providers") },
                        leadingIcon = { Icon(Icons.Default.Tune, null) },
                        onClick = { moreExpanded = false; onPageChange(AppPage.Providers) }
                    )
                    DropdownMenuItem(
                        text = { Text("Settings") },
                        leadingIcon = { Icon(Icons.Default.Settings, null) },
                        onClick = { moreExpanded = false; onPageChange(AppPage.Settings) }
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text("Nimble", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("On-device AI", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Spacer(Modifier.width(9.dp))
                Column {
                    Text("Active model", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    modifier: Modifier = Modifier, onOpenArtifact: (String) -> Unit = {}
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
        val coroutineScope = rememberCoroutineScope()
        val showScrollToBottom by remember(listState) {
            derivedStateOf {
                val layout = listState.layoutInfo
                val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
                layout.totalItemsCount > 0 && lastVisible < layout.totalItemsCount - 1
            }
        }
        Box(modifier = modifier.fillMaxSize()) {
            LazyColumn(
                state = listState, modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    MessageRow(message, onCopyMessage, onRegenerateMessage, onEditMessage, onPrompt, onOpenArtifact)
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
            if (showScrollToBottom) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shadowElevation = 4.dp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).size(42.dp)
                        .clickable {
                            val lastItem = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                            coroutineScope.launch { listState.animateScrollToItem(lastItem) }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.KeyboardArrowDown, "Scroll to latest message", modifier = Modifier.size(25.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageRow(
    message: UiMessage,
    onCopy: (String) -> Unit,
    onRegenerate: (Long) -> Unit,
    onEdit: (Long, String) -> Unit,
    onPrompt: (String) -> Unit,
    onOpenArtifact: (String) -> Unit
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
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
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
            MarkdownContent(message.content)
            if (message.inlineUiSpec.isNotBlank()) {
                InlineUiRenderer(
                    specJson = message.inlineUiSpec,
                    onPrompt = onPrompt,
                    onOpenArtifact = onOpenArtifact,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            if (message.artifactPaths.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Created files", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    message.artifactPaths.distinct().forEach { artifactPath ->
                        ArtifactAttachment(artifactPath, onOpenArtifact)
                    }
                }
            }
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
    busy: Boolean, onSend: () -> Unit, onStop: () -> Unit,
    onCreateArtifact: () -> Unit, onBrowseWorkspace: () -> Unit,
    onOpenTerminal: () -> Unit, onOpenMemory: () -> Unit, onOpenProviders: () -> Unit
) {
    var toolsExpanded by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(27.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f))
            ) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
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
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            IconButton(onClick = { toolsExpanded = true }, modifier = Modifier.size(42.dp)) {
                                Icon(Icons.Default.Add, "More actions", modifier = Modifier.size(25.dp))
                            }
                            DropdownMenu(expanded = toolsExpanded, onDismissRequest = { toolsExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("Create a file") },
                                    leadingIcon = { Icon(Icons.Default.Description, null) },
                                    onClick = { toolsExpanded = false; onCreateArtifact() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Browse workspace") },
                                    leadingIcon = { Icon(Icons.Default.FolderOpen, null) },
                                    onClick = { toolsExpanded = false; onBrowseWorkspace() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Open terminal") },
                                    leadingIcon = { Icon(Icons.Default.Terminal, null) },
                                    onClick = { toolsExpanded = false; onOpenTerminal() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Memory") },
                                    leadingIcon = { Icon(Icons.Default.Memory, null) },
                                    onClick = { toolsExpanded = false; onOpenMemory() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Model providers") },
                                    leadingIcon = { Icon(Icons.Default.Tune, null) },
                                    onClick = { toolsExpanded = false; onOpenProviders() }
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (busy) {
                            FilledIconButton(onClick = onStop, modifier = Modifier.size(42.dp)) {
                                Icon(Icons.Default.Stop, "Stop generation")
                            }
                        } else {
                            FilledIconButton(
                                onClick = onSend, enabled = value.isNotBlank(),
                                modifier = Modifier.size(42.dp)
                            ) { Icon(Icons.Default.ArrowUpward, "Send message") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtifactAttachment(path: String, onOpen: (String) -> Unit) {
    val name = path.substringAfterLast('/').ifBlank { path }
    val extension = name.substringAfterLast('.', "").lowercase()
    val isCode = extension in setOf("kt", "kts", "java", "js", "mjs", "ts", "tsx", "jsx", "py", "json", "html", "css", "xml", "sql", "sh", "yaml", "yml")
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth().clickable { onOpen(path) }
    ) {
        Row(
            Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(11.dp)) {
                Icon(
                    if (isCode) Icons.Default.Code else Icons.Default.Description,
                    null, modifier = Modifier.padding(9.dp).size(21.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(path, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text("Open in Canvas", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            }
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CanvasEditorDialog(
    path: String, content: String, status: String,
    onDismiss: () -> Unit, onSave: (String, String) -> Unit, onDelete: (String) -> Unit
) {
    var draftPath by remember(path) { mutableStateOf(path) }
    var draftContent by remember(path, content) { mutableStateOf(content) }
    var preview by remember(path) { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val extension = draftPath.substringAfterLast('.', "").lowercase()
    val markdown = extension in setOf("md", "markdown")
    val code = extension in setOf("kt", "kts", "java", "js", "mjs", "ts", "tsx", "jsx", "py", "json", "html", "css", "xml", "sql", "sh", "yaml", "yml")
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(7.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
        ) {
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Canvas", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text("Edit and preview your file", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close canvas") }
                }
                OutlinedTextField(
                    value = draftPath,
                    onValueChange = { draftPath = it },
                    label = { Text("File name or path") },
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
                    Spacer(Modifier.width(7.dp))
                    FilterChip(
                        selected = preview,
                        onClick = { preview = true },
                        enabled = draftPath.isNotBlank(),
                        label = { Text("Preview") },
                        leadingIcon = { Icon(Icons.Default.Visibility, null, modifier = Modifier.size(16.dp)) }
                    )
                    Spacer(Modifier.weight(1f))
                    if (path.isNotBlank()) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, "Delete file", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    FilledIconButton(
                        onClick = { onSave(draftPath.trim(), draftContent) },
                        enabled = draftPath.isNotBlank() && !preview
                    ) { Icon(Icons.Default.Save, "Save file") }
                }
                Spacer(Modifier.height(8.dp))
                if (preview) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        if (markdown) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                                MarkdownContent(draftContent)
                            }
                        } else {
                            SelectionContainer {
                                Text(
                                    draftContent.ifBlank { "This file is empty." },
                                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                                    fontSize = 12.sp,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = draftContent,
                        onValueChange = { draftContent = it },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        placeholder = { Text("Write or edit your file…") },
                        minLines = 8,
                        maxLines = 40,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontSize = 13.sp,
                            fontFamily = if (code) androidx.compose.ui.text.font.FontFamily.Monospace else androidx.compose.ui.text.font.FontFamily.Default
                        )
                    )
                }
                if (status.isNotBlank()) {
                    Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this file?") },
            text = { Text("Delete $path from Nimble's private workspace? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete(path) }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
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
