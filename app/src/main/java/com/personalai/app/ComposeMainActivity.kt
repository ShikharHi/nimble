package com.personalai.app

import android.os.Bundle
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import com.personalai.app.agent.AgentBackend
import com.personalai.app.agent.model.AgentEvent
import com.personalai.app.agent.model.AgentProvider
import com.personalai.app.agent.model.AgentToolCall
import com.personalai.app.agent.runtime.ToolApproval
import com.personalai.app.agent.workspace.WorkspaceArtifact
import com.personalai.app.agent.terminal.TermuxCommandClient
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import com.personalai.app.core.PersonalizationBuilder
import com.personalai.app.data.preferences.AppPreferences
import com.personalai.app.data.repositories.ProviderRepository
import com.personalai.app.memory.MemoryBackupController
import com.personalai.app.memory.MemoryManager
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

internal enum class AppPage { Chat, Conversations, Memory, Providers, Artifacts, Terminal, Settings }
internal data class UiMessage(val id: Long, val role: String, val content: String, val artifactPaths: List<String> = emptyList(), val inlineUiSpec: String = "")
internal data class ProviderDraft(
    val id: String,
    val name: String,
    val baseUrl: String,
    val model: String,
    val token: String,
    val systemPrompt: String,
    val headers: String,
    val temperature: String = "0.7",
    val maxTokens: String = "1200",
    val timeoutSeconds: String = "90",
    val contextWindow: String = "8192",
    val streaming: Boolean = true,
    val isNew: Boolean = false
)

class ComposeMainActivity : ComponentActivity() {
    private lateinit var db: AppDb
    private lateinit var preferences: AppPreferences
    private lateinit var secretStore: SecretStore
    private lateinit var providerRepository: ProviderRepository
    private lateinit var embeddingEngine: LocalEmbeddingEngine
    private lateinit var memoryManager: MemoryManager
    private lateinit var memoryBackup: MemoryBackupController
    private lateinit var agentBackend: AgentBackend
    private var agentJob: Job? = null
    private var agentConversationId: String = ""
    private var approvalDialog: android.app.AlertDialog? = null
    private val background: ExecutorService = Executors.newFixedThreadPool(3)

    private var page by mutableStateOf(AppPage.Chat)
    private var conversationId by mutableStateOf("")
    private var pendingSearchMessageId by mutableLongStateOf(-1L)
    private var scrollTargetMessageId by mutableLongStateOf(-1L)
    private var conversationTitle by mutableStateOf("New conversation")
    private var messages = mutableStateListOf<UiMessage>()
    private var chats by mutableStateOf(emptyList<AppDb.Conversation>())
    private var providerConfigs by mutableStateOf(emptyList<ApiConfig>())
    private var activeProviderId by mutableStateOf("")
    private var memoryItems by mutableStateOf(emptyList<AppDb.Memory>())
    private var memoryRecallEnabled by mutableStateOf(true)
    private var automaticMemoryEnabled by mutableStateOf(true)
    private var semanticMemoryEnabled by mutableStateOf(false)
    private var embeddingModelInstalled by mutableStateOf(false)
    private var lightTheme by mutableStateOf(false)
    private var drawerOpen by mutableStateOf(false)
    private var isPreparing by mutableStateOf(false)
    private var isPreparingForVisibleConversation by mutableStateOf(false)
    private var isGenerating by mutableStateOf(false)
    private var isStreaming by mutableStateOf(false)
    private var streamText by mutableStateOf("")
    private var statusText by mutableStateOf("")
    private var inlineError by mutableStateOf("")
    private var memoryStatus by mutableStateOf("Your personal context is stored on this device.")
    private var modelDownloadProgress by mutableIntStateOf(-1)
    private var providerDraft by mutableStateOf<ProviderDraft?>(null)
    private var providerToDelete by mutableStateOf<ApiConfig?>(null)
    private var memoryEditorOpen by mutableStateOf(false)
    private var memoryToEdit by mutableStateOf<AppDb.Memory?>(null)
    private var clearMemoryConfirm by mutableStateOf(false)
    private var semanticSuggestionOpen by mutableStateOf(false)
    private var semanticSuggestionMessage by mutableStateOf("")
    private var workspaceArtifacts by mutableStateOf(emptyList<WorkspaceArtifact>())
    private var selectedArtifactPath by mutableStateOf("")
    private var selectedArtifactContent by mutableStateOf("")
    private var artifactStatus by mutableStateOf("")
    private var terminalOutput by mutableStateOf("Nimble workspace terminal\nType help to see supported commands.\n")
    private var terminalWorkingDirectory by mutableStateOf(".")
    private var terminalBusy by mutableStateOf(false)
    private var termuxStatus by mutableStateOf("Termux has not been checked yet.")
    private var termuxTesting by mutableStateOf(false)
    private var hasBeenDestroyed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        preferences = AppPreferences(this)
        lightTheme = preferences.getBoolean("light_theme", false)
        db = AppDb(this)
        secretStore = SecretStore(this)
        providerRepository = ProviderRepository(db, secretStore, preferences)
        embeddingEngine = LocalEmbeddingEngine(this)
        memoryManager = MemoryManager(this, db, embeddingEngine)
        memoryBackup = MemoryBackupController(
            this, db, memoryManager, background,
            object : MemoryBackupController.Listener {
                override fun onMessage(message: String) = toast(message)
                override fun onImportCompleted(count: Int) {
                    refreshMemoryState()
                }
            }
        )
        refreshProviderState()
        refreshMemoryState()
        agentBackend = AgentBackend(
            this, db, ToolApproval { call -> requestToolApproval(call) },
            queryEmbedding = { query ->
                if (memoryManager.isSemanticRetrievalEnabled() && embeddingEngine.isInstalled()) {
                    runCatching { embeddingEngine.embed(query) }.getOrNull()
                } else null
            },
            tavilyApiKey = { runCatching { secretStore.get(SecretStore.TAVILY_API_KEY) }.getOrDefault("") }
        )
        val existing = db.conversations(false)
        conversationId = existing.firstOrNull()?.id ?: db.createConversation()
        refreshChats()
        refreshMessages()
        setContent {
            PersonalAiComposeTheme(lightTheme = lightTheme) {
                PersonalAiApp(
                    page = page,
                    title = pageTitle(),
                    conversationTitle = conversationTitle,
                    modelSummary = activeProviderSummary(),
                    chats = chats,
                    providers = providerConfigs,
                    activeProviderId = activeProviderId,
                    memoryItems = memoryItems,
                    memoryRecallEnabled = memoryRecallEnabled,
                    automaticMemoryEnabled = automaticMemoryEnabled,
                    semanticMemoryEnabled = semanticMemoryEnabled,
                    embeddingModelInstalled = embeddingModelInstalled,
                    memoryStatus = memoryStatus,
                    modelDownloadProgress = modelDownloadProgress,
                    conversationId = conversationId,
                    scrollTargetMessageId = scrollTargetMessageId,
                    onSearchTargetConsumed = { scrollTargetMessageId = -1L },
                    messages = messages,
                    isPreparing = isPreparing,
                    isPreparingForVisibleConversation = isPreparingForVisibleConversation,
                    isGenerating = isGenerating,
                    isStreaming = isStreaming,
                    streamText = streamText,
                    statusText = statusText,
                    inlineError = inlineError,
                    drawerOpen = drawerOpen,
                    lightTheme = lightTheme,
                    onDrawerChange = { drawerOpen = it },
                    onPageChange = {
                        page = it
                        drawerOpen = false
                        refreshChats()
                        if (it == AppPage.Providers) refreshProviderState()
                        if (it == AppPage.Memory) { refreshMemoryState(); refreshMemoryStatus() }
                        if (it == AppPage.Artifacts) refreshArtifacts()
                    },
                    onNewChat = { createNewChat() },
                    onOpenConversation = { openConversation(it) },
                    onSend = { sendMessage(it) },
                    onStop = { stopGeneration() },
                    onCopyMessage = { copyMessage(it) },
                    onRegenerateMessage = { regenerateAssistant(it) },
                    onEditMessage = { messageId, edited -> editUserMessage(messageId, edited) },
                    onOpenProviders = { page = AppPage.Providers; drawerOpen = false; refreshProviderState() },
                    termuxStatus = termuxStatus,
                    termuxTesting = termuxTesting,
                    onTestTermux = { testTermuxConnection() },
                    onInstallTermux = { openTermuxInstallPage() },
                    onSaveSettings = { assistantName, preferredName, personality, detailed, light ->
                        preferences.shared().edit()
                            .putString("ai_name", assistantName)
                            .putString("preferred_name", preferredName)
                            .putString("personality", personality)
                            .putBoolean("detailed_responses", detailed)
                            .putBoolean("light_theme", light)
                            .apply()
                        lightTheme = light
                        toast("Settings saved.")
                    },
                    onEditProvider = { openProviderEditor(it) },
                    onActivateProvider = { config ->
                        providerRepository.setActiveId(config.id)
                        refreshProviderState()
                        toast("Using " + config.name)
                    },
                    onTestProvider = { testProvider(it) },
                    onTestProviderConfig = { testProviderConfig(it) },
                    onDeleteProvider = { providerToDelete = it },
                    onAddMemory = { memoryToEdit = null; memoryEditorOpen = true },
                    onEditMemory = { memoryToEdit = it; memoryEditorOpen = true },
                    onPinMemory = { memory -> db.toggleMemoryPin(memory.id, !memory.pinned); refreshMemoryState() },
                    onDeleteMemory = { memory -> db.deleteMemory(memory.id); refreshMemoryState() },
                    onMemoryRecallChange = { memoryManager.setRecallEnabled(it); refreshMemoryState() },
                    onAutomaticSaveChange = { memoryManager.setAutomaticSaveEnabled(it); refreshMemoryState() },
                    onSemanticChange = { enabled -> setSemanticMemory(enabled) },
                    onInstallModel = { installEmbeddingModel() },
                    onRemoveModel = { memoryManager.removeModel(); refreshMemoryState(); toast("Local model removed. Keyword recall remains available.") },
                    onExportMemory = { memoryBackup.exportMemories() },
                    onImportMemory = { memoryBackup.importMemories() },
                    onClearMemory = { clearMemoryConfirm = true },
                    onConversationAction = { action, item -> handleConversationAction(action, item) },
                    onSearchResult = { result -> openConversation(result.conversationId, result.messageId) },
                    onShareConversation = { exportConversation(it) },
                    onSearchQuery = { query -> db.searchMessageResults(query) },
                    onRefreshMemoryStatus = { refreshMemoryStatus() },
                    artifacts = workspaceArtifacts,
                    selectedArtifactPath = selectedArtifactPath,
                    selectedArtifactContent = selectedArtifactContent,
                    artifactStatus = artifactStatus,
                    onRefreshArtifacts = { refreshArtifacts() },
                    onNewArtifact = { selectedArtifactPath = ""; selectedArtifactContent = ""; artifactStatus = "" },
                    onOpenArtifact = { openArtifact(it) },
                    onSaveArtifact = { path, content -> saveArtifact(path, content) },
                    onDeleteArtifact = { deleteArtifact(it) },
                    terminalOutput = terminalOutput,
                    terminalWorkingDirectory = terminalWorkingDirectory,
                    terminalBusy = terminalBusy,
                    onRunTerminalCommand = { command, directory -> runTerminalCommand(command, directory) },
                    onClearTerminalOutput = { terminalOutput = "Nimble workspace terminal\nType help to see supported commands.\n" },
                    providerDraft = providerDraft,
                    onDismissProvider = { providerDraft = null },
                    onSaveProvider = { saveProvider(it) },
                    onTestProviderDraft = { testProvider(it) },
                    providerToDelete = providerToDelete,
                    onDismissDeleteProvider = { providerToDelete = null },
                    onConfirmDeleteProvider = {
                        providerToDelete?.let { providerRepository.delete(it.id) }
                        providerToDelete = null
                        refreshProviderState()
                    },
                    memoryEditorOpen = memoryEditorOpen,
                    memoryToEdit = memoryToEdit,
                    onDismissMemoryEditor = { memoryEditorOpen = false },
                    onSaveMemoryEditor = { category, content -> saveMemory(category, content, "") },
                    clearMemoryConfirm = clearMemoryConfirm,
                    onDismissClearMemory = { clearMemoryConfirm = false },
                    onConfirmClearMemory = {
                        memoryManager.clearAll()
                        clearMemoryConfirm = false
                        refreshMemoryState()
                        memoryStatus = "Your personal memory is empty."
                    },
                    semanticSuggestionOpen = semanticSuggestionOpen,
                    semanticSuggestionMessage = semanticSuggestionMessage,
                    onDismissSemanticSuggestion = { semanticSuggestionOpen = false; preferences.putBoolean("semantic_prompt_dismissed", true) },
                    onAcceptSemanticSuggestion = { semanticSuggestionOpen = false; installEmbeddingModel() }
                )
            }
        }
        refreshMemoryStatus()
    }

    private fun pageTitle(): String = when (page) {
        AppPage.Chat -> preferences.getString("ai_name", "Personal AI")
        AppPage.Conversations -> "Your conversations"
        AppPage.Memory -> "Memory"
        AppPage.Providers -> "Model providers"
        AppPage.Artifacts -> "Workspace files"
        AppPage.Terminal -> "Terminal"
        AppPage.Settings -> "Settings"
    }

    private fun activeProviderSummary(): String {
        val id = providerRepository.activeId()
        val active = providerRepository.all().firstOrNull { it.id == id }
        return if (active == null) "No model connected" else active.name + " · " + (active.model ?: "")
    }

    private fun refreshProviderState() {
        if (!::providerRepository.isInitialized) return
        providerConfigs = providerRepository.all()
        activeProviderId = providerRepository.activeId()
    }

    private fun refreshMemoryState() {
        if (!::db.isInitialized || !::memoryManager.isInitialized) return
        memoryItems = db.memories(null)
        memoryRecallEnabled = preferences.getBoolean("memory_enabled", true)
        automaticMemoryEnabled = memoryManager.isAutomaticSaveEnabled()
        semanticMemoryEnabled = memoryManager.isSemanticRetrievalEnabled()
        embeddingModelInstalled = memoryManager.isModelInstalled()
    }

    private fun refreshChats() {
        if (!::db.isInitialized) return
        chats = db.conversations(true)
        conversationTitle = db.conversationTitle(conversationId).ifBlank { "New conversation" }
    }

    private fun refreshMessages() {
        if (!::db.isInitialized || conversationId.isBlank()) return
        messages.clear()
        val rows = if (pendingSearchMessageId > 0L) {
            db.messagesAroundMessage(conversationId, pendingSearchMessageId, 18, 18)
        } else {
            db.messages(conversationId, 100)
        }
        rows.forEach { message -> messages.add(UiMessage(message.id, message.role, message.content, message.artifactPaths, message.inlineUiSpec)) }
        if (pendingSearchMessageId > 0L) scrollTargetMessageId = pendingSearchMessageId
        pendingSearchMessageId = -1L
        refreshChats()
    }

    private fun refreshArtifacts() {
        if (!::agentBackend.isInitialized) return
        background.execute {
            val result = runCatching { agentBackend.workspace.artifacts("default") }
            runOnUiThread {
                if (hasBeenDestroyed || isDestroyed) return@runOnUiThread
                result.onSuccess { workspaceArtifacts = it }
                    .onFailure { artifactStatus = "Could not load artifacts: " + (it.message ?: "unknown error") }
            }
        }
    }

    private fun openArtifact(path: String) {
        if (path.isBlank()) {
            selectedArtifactPath = ""
            selectedArtifactContent = ""
            artifactStatus = ""
            return
        }
        selectedArtifactPath = path
        selectedArtifactContent = ""
        artifactStatus = "Opening $path…"
        background.execute {
            val result = runCatching { agentBackend.workspace.read("default", path, 256 * 1024) }
            runOnUiThread {
                if (hasBeenDestroyed || isDestroyed) return@runOnUiThread
                result.onSuccess {
                    selectedArtifactContent = it
                    artifactStatus = "Opened $path"
                }.onFailure {
                    artifactStatus = "Could not open file: " + (it.message ?: "unknown error")
                }
            }
        }
    }

    private fun saveArtifact(path: String, content: String) {
        if (path.isBlank()) {
            artifactStatus = "Enter a file path first."
            return
        }
        artifactStatus = "Saving $path…"
        background.execute {
            val result = runCatching { agentBackend.workspace.write("default", path, content) }
            runOnUiThread {
                if (hasBeenDestroyed || isDestroyed) return@runOnUiThread
                result.onSuccess {
                    selectedArtifactPath = path
                    selectedArtifactContent = content
                    artifactStatus = it
                    refreshArtifacts()
                }.onFailure {
                    artifactStatus = "Could not save artifact: " + (it.message ?: "unknown error")
                }
            }
        }
    }

    private fun deleteArtifact(path: String) {
        background.execute {
            val result = runCatching { agentBackend.workspace.deleteFile("default", path) }
            runOnUiThread {
                if (hasBeenDestroyed || isDestroyed) return@runOnUiThread
                result.onSuccess {
                    selectedArtifactPath = ""
                    selectedArtifactContent = ""
                    artifactStatus = it
                    refreshArtifacts()
                }.onFailure {
                    artifactStatus = "Could not delete artifact: " + (it.message ?: "unknown error")
                }
            }
        }
    }

    private fun runTerminalCommand(command: String, directory: String) {
        if (terminalBusy || command.isBlank()) return
        terminalBusy = true
        terminalOutput = (terminalOutput + "\n$ " + command + "\n").takeLast(24_000)
        lifecycleScope.launch(Dispatchers.IO) {
            val result = runCatching {
                agentBackend.terminal.execute("default", command, directory.ifBlank { "." })
            }
            withContext(Dispatchers.Main) {
                if (hasBeenDestroyed || isDestroyed) return@withContext
                terminalBusy = false
                result.onSuccess { terminalResult ->
                    terminalWorkingDirectory = terminalResult.workingDirectory
                    terminalOutput = (terminalOutput +
                        terminalResult.output +
                        "\n[exit " + terminalResult.exitCode + "]\n").takeLast(24_000)
                    refreshArtifacts()
                }.onFailure { error ->
                    terminalOutput = (terminalOutput + "[error] " + (error.message ?: "Command failed.") + "\n").takeLast(24_000)
                }
            }
        }
    }

    private fun testTermuxConnection() {
        if (termuxTesting) return
        termuxTesting = true
        termuxStatus = "Checking Termux installation, permission, and command execution…"
        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    TermuxCommandClient(this@ComposeMainActivity).run(
                        "printf 'NIMBLE_TERMUX_READY\\n'; printf 'python: '; command -v python || true; printf 'node: '; command -v node || true; printf 'git: '; command -v git || true"
                    )
                }
                termuxStatus = buildString {
                    append(if (result.exitCode == 0) "Connection successful." else "Connection returned exit code ${result.exitCode}.")
                    val output = result.combinedOutput
                    if (output.isNotBlank()) append("\n").append(output.take(1800))
                }
            } catch (error: Exception) {
                termuxStatus = "Connection failed: " + (error.message ?: "Unable to connect to Termux.").take(700)
            } finally {
                termuxTesting = false
            }
        }
    }

    private fun openTermuxInstallPage() {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://f-droid.org/packages/com.termux/")))
        }.onFailure { toast("Could not open the Termux download page.") }
    }

    private fun createNewChat() {
        if (agentJob?.isActive == true) {
            toast("Finish the current response before starting a new chat.")
            drawerOpen = false
            return
        }
        conversationId = db.createConversation()
        page = AppPage.Chat
        inlineError = ""
        streamText = ""
        refreshMessages()
        drawerOpen = false
    }

    private fun openConversation(id: String, messageId: Long = -1L) {
        conversationId = id
        pendingSearchMessageId = messageId
        if (messageId <= 0L) scrollTargetMessageId = -1L
        page = AppPage.Chat
        inlineError = ""
        isPreparing = false
        isPreparingForVisibleConversation = false
        isGenerating = agentJob?.isActive == true && agentConversationId == id
        isStreaming = false
        streamText = ""
        statusText = if (isGenerating) "Nimble is working…" else ""
        refreshMessages()
        drawerOpen = false
    }

    private fun sendMessage(raw: String): Boolean {
        val value = raw.trim()
        if (value.isEmpty()) return false
        if (agentJob?.isActive == true) {
            toast("Wait for the current task to finish.")
            return false
        }
        val provider = activeAgentProvider() ?: return false
        maybeSuggestSemanticMemory(value)
        db.addMessage(conversationId, "user", value)
        refreshMessages()
        inlineError = ""
        startAgentRun(provider, conversationId, value)
        return true
    }


    private fun maybeSuggestSemanticMemory(message: String) {
        if (embeddingEngine.isInstalled() ||
            preferences.getBoolean("semantic_memory", false) ||
            preferences.getBoolean("semantic_prompt_dismissed", false) ||
            !looksLikeMemoryRecall(message)) return
        semanticSuggestionMessage = message
        semanticSuggestionOpen = true
    }

    private fun looksLikeMemoryRecall(message: String): Boolean {
        val value = message.lowercase()
        return listOf("last week", "previous chat", "earlier conversation", "what did i tell",
            "what did i say", "what did we decide", "we discussed", "remember when",
            "from our last", "in a previous").any(value::contains)
    }

    private fun activeAgentProvider(): AgentProvider? {
        val config = try {
            providerRepository.activeConfig()
        } catch (error: Exception) {
            toast("Could not read the saved provider token. Check your provider settings.")
            return null
        }
        if (config == null || config.baseUrl.isNullOrBlank() || config.model.isNullOrBlank()) {
            toast("Connect a model provider before sending a message.")
            page = AppPage.Providers
            return null
        }
        val baseUrl = config.baseUrl.orEmpty()
        val model = config.model.orEmpty()
        val localEndpoint = baseUrl.startsWith("http://127.0.0.1") || baseUrl.startsWith("http://localhost")
        if (config.token.isNullOrBlank() && !localEndpoint) {
            toast("Add an API token for this provider.")
            page = AppPage.Providers
            return null
        }
        try {
            PersonalizationBuilder.apply(config, preferences)
            val headers = LinkedHashMap<String, String>()
            if (!config.headers.isNullOrBlank()) {
                val json = JSONObject(config.headers)
                val keys = json.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    headers[key] = json.getString(key)
                }
            }
            return agentBackend.provider(
                config.name ?: "Provider", baseUrl, model, config.token ?: "",
                headers, config.temperature, config.maxTokens, config.timeoutSeconds,
                config.systemPrompt ?: ""
            )
        } catch (error: Exception) {
            toast("Could not prepare the agent provider: " + (error.message ?: "unknown error"))
            return null
        }
    }

    private fun startAgentRun(provider: AgentProvider, targetConversationId: String, userText: String) {
        agentJob?.cancel()
        agentConversationId = targetConversationId
        isPreparing = true
        isPreparingForVisibleConversation = targetConversationId == conversationId
        isGenerating = true
        isStreaming = false
        streamText = ""
        statusText = "Preparing Nimble…"
        inlineError = ""
        val createdArtifactPaths = linkedSetOf<String>()
        var inlineUiSpec = ""
        agentJob = lifecycleScope.launch(Dispatchers.IO) {
            try {
                val result = agentBackend.runtime.run(provider, targetConversationId, userText, onEvent = { event ->
                    withContext(Dispatchers.Main) {
                        when (event) {
                            is AgentEvent.Thinking -> {
                                isPreparing = false
                                isPreparingForVisibleConversation = false
                                statusText = if (event.step == 1) "Thinking…" else "Continuing task · step " + event.step
                            }
                            is AgentEvent.ToolRequested -> statusText = "Preparing " + event.call.name + "…"
                            is AgentEvent.AwaitingApproval -> statusText = "Waiting for your approval · " + event.call.name
                            is AgentEvent.ToolStarted -> statusText = "Using " + event.call.name + "…"
                            is AgentEvent.ToolCompleted -> {
                                statusText = "Finished " + event.call.name
                                if (event.call.name == "workspace_write") {
                                    event.call.arguments.optString("path").trim().takeIf { it.isNotEmpty() }?.let(createdArtifactPaths::add)
                                }
                                if (event.call.name == "present_ui") {
                                    inlineUiSpec = event.output
                                }
                                if (event.call.name in setOf("workspace_write", "workspace_mkdir", "terminal_exec")) {
                                    refreshArtifacts()
                                }
                            }
                            is AgentEvent.ToolFailed -> statusText = "Tool failed · " + event.call.name
                            is AgentEvent.Completed -> statusText = ""
                            is AgentEvent.Failed -> statusText = "Task failed"
                        }
                    }
                })
                withContext(Dispatchers.Main) {
                    db.addMessage(targetConversationId, "assistant", result.answer, createdArtifactPaths.toList(), inlineUiSpec)
                    refreshArtifacts()
                    if (conversationId == targetConversationId) refreshMessages()
                    refreshChats()
                    isPreparing = false
                    isPreparingForVisibleConversation = false
                    isGenerating = false
                    isStreaming = false
                    streamText = ""
                    statusText = ""
                    agentJob = null
                }
            } catch (cancelled: CancellationException) {
                withContext(Dispatchers.Main) {
                    isPreparing = false
                    isPreparingForVisibleConversation = false
                    isGenerating = false
                    isStreaming = false
                    statusText = "Task stopped"
                    agentJob = null
                }
            } catch (error: Exception) {
                withContext(Dispatchers.Main) {
                    isPreparing = false
                    isPreparingForVisibleConversation = false
                    isGenerating = false
                    isStreaming = false
                    statusText = "Task failed"
                    inlineError = "Nimble could not complete the task: " + (error.message ?: "unknown error")
                    agentJob = null
                }
            }
        }
    }

    private suspend fun requestToolApproval(call: AgentToolCall): Boolean =
        suspendCancellableCoroutine { continuation ->
            runOnUiThread {
                if (isFinishing || isDestroyed) {
                    if (continuation.isActive) continuation.resume(false)
                    return@runOnUiThread
                }
                val dialog = android.app.AlertDialog.Builder(this)
                    .setTitle("Allow Nimble to act?")
                    .setMessage(call.name + "\n\n" + call.arguments.toString(2))
                    .setPositiveButton("Allow") { _, _ -> if (continuation.isActive) continuation.resume(true) }
                    .setNegativeButton("Deny") { _, _ -> if (continuation.isActive) continuation.resume(false) }
                    .setOnCancelListener { if (continuation.isActive) continuation.resume(false) }
                    .create()
                approvalDialog = dialog
                dialog.setOnDismissListener { if (approvalDialog === dialog) approvalDialog = null }
                dialog.show()
                continuation.invokeOnCancellation { runOnUiThread { dialog.dismiss() } }
            }
        }

    private fun stopGeneration() {
        approvalDialog?.dismiss()
        approvalDialog = null
        agentJob?.cancel()
        agentJob = null
        isPreparing = false
        isPreparingForVisibleConversation = false
        isGenerating = false
        isStreaming = false
        streamText = ""
        statusText = "Task stopped"
    }

    private fun copyMessage(content: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Message", content))
            toast("Copied to clipboard")
        }
    }

    private fun regenerateAssistant(messageId: Long) {
        if (agentJob?.isActive == true) {
            toast("Stop the current response first.")
            return
        }
        if (!db.removeAssistantMessageAndFollowing(conversationId, messageId)) {
            toast("That response is no longer available to regenerate.")
            return
        }
        val remaining = db.messages(conversationId, 1)
        if (remaining.isEmpty() || remaining.first().role != "user") {
            toast("There is no user message before that response.")
            refreshMessages()
            return
        }
        refreshMessages()
        requestAssistantTurn(conversationId)
    }

    private fun editUserMessage(messageId: Long, updatedText: String) {
        if (agentJob?.isActive == true) {
            toast("Wait for the current response to finish before editing.")
            return
        }
        val updated = updatedText.trim()
        if (updated.isEmpty()) {
            toast("Message cannot be empty.")
            return
        }
        if (!db.editUserMessageAndDeleteFollowing(conversationId, messageId, updated)) {
            toast("That message is no longer available to edit.")
            return
        }
        refreshMessages()
        requestAssistantTurn(conversationId)
    }

    private fun requestAssistantTurn(targetConversationId: String) {
        if (agentJob?.isActive == true) {
            toast("Stop the current task first.")
            return
        }
        val provider = activeAgentProvider() ?: return
        val latest = db.messages(targetConversationId, 1).lastOrNull()
        if (latest == null || latest.role != "user") {
            toast("There is no user message to send.")
            return
        }
        startAgentRun(provider, targetConversationId, latest.content)
    }

    private fun openProviderEditor(config: ApiConfig?) {
        if (config == null) {
            providerDraft = ProviderDraft(UUID.randomUUID().toString(), "My provider", "", "", "", "", "", isNew = true)
            return
        }
        val providerId = config.id ?: run {
            toast("This provider has no saved ID. Re-save it in provider settings.")
            return
        }
        val token = try { providerRepository.readToken(providerId) } catch (error: Exception) {
            toast("Could not read the saved token.")
            return
        }
        providerDraft = ProviderDraft(
            providerId, config.name ?: "", config.baseUrl ?: "", config.model ?: "",
            token ?: "", config.systemPrompt ?: "", config.headers ?: "",
            config.temperature.toString(), config.maxTokens.toString(), config.timeoutSeconds.toString(),
            config.contextWindow.toString(), config.streaming
        )
    }

    private fun saveProvider(draft: ProviderDraft) {
        val localEndpoint = draft.baseUrl.startsWith("http://127.0.0.1") || draft.baseUrl.startsWith("http://localhost")
        if (draft.name.isBlank() || draft.baseUrl.isBlank() || draft.model.isBlank() || (draft.token.isBlank() && !localEndpoint)) {
            toast("Name, API URL, and model are required; remote providers also need a token.")
            return
        }
        val config = ApiConfig().apply {
            id = draft.id
            name = draft.name.trim()
            baseUrl = draft.baseUrl.trim()
            model = draft.model.trim()
            token = draft.token
            systemPrompt = draft.systemPrompt
            headers = draft.headers
            temperature = draft.temperature.toDoubleOrNull() ?: 0.7
            maxTokens = (draft.maxTokens.toIntOrNull() ?: 1200).coerceIn(1, 32768)
            timeoutSeconds = (draft.timeoutSeconds.toIntOrNull() ?: 90).coerceIn(5, 300)
            contextWindow = (draft.contextWindow.toIntOrNull() ?: 8192).coerceIn(512, 200000)
            streaming = draft.streaming
        }
        try {
            providerRepository.save(config)
            if (providerRepository.activeId().isBlank() || draft.isNew || providerRepository.activeId() == config.id) {
                providerRepository.setActiveId(config.id)
            }
            providerDraft = null
            refreshProviderState()
            toast("Provider saved securely.")
        } catch (error: Exception) {
            toast("Could not save provider: " + (error.message ?: "unknown error"))
        }
    }

    private fun testProviderConfig(config: ApiConfig) {
        val providerId = config.id ?: run {
            toast("This provider has no saved ID.")
            return
        }
        val token = try { providerRepository.readToken(providerId) } catch (_: Exception) { "" }
        testProvider(ProviderDraft(providerId, config.name ?: "", config.baseUrl ?: "", config.model ?: "", token, config.systemPrompt ?: "", config.headers ?: ""))
    }

    private fun testProvider(draft: ProviderDraft) {
        val localEndpoint = draft.baseUrl.startsWith("http://127.0.0.1") || draft.baseUrl.startsWith("http://localhost")
        if (draft.baseUrl.isBlank() || draft.model.isBlank() || (draft.token.isBlank() && !localEndpoint)) {
            toast("Enter the API URL and model ID; remote providers also need a token.")
            return
        }
        val config = ApiConfig().apply {
            id = draft.id; name = draft.name; baseUrl = draft.baseUrl; model = draft.model
            token = draft.token; systemPrompt = draft.systemPrompt; headers = draft.headers
            timeoutSeconds = (draft.timeoutSeconds.toIntOrNull() ?: 90).coerceIn(5, 300)
            contextWindow = (draft.contextWindow.toIntOrNull() ?: 8192).coerceIn(512, 200000)
            streaming = false
        }
        toast("Testing provider connection…")
        background.execute {
            try {
                val body = JSONArray().put(JSONObject().put("role", "user").put("content", "Reply with OK."))
                OpenAiClient().complete(config, body)
                runOnUiThread { if (!isDestroyed) toast("Provider connection successful.") }
            } catch (error: Exception) {
                runOnUiThread { if (!isDestroyed) toast("Connection failed: " + (error.message ?: "unknown error")) }
            }
        }
    }

    private fun saveMemory(category: String, content: String, source: String) {
        if (content.isBlank()) {
            toast("Memory cannot be empty.")
            return
        }
        val existing = memoryToEdit
        if (existing == null) {
            val saved = db.saveMemory(category, content, source)
            if (!saved) {
                toast("That memory is already saved.")
                return
            }
            memoryManager.queueEmbedding(background, db.findMemoryId(content.trim(), source), content.trim())
        } else {
            db.updateMemory(existing.id, category, content)
            memoryManager.queueEmbedding(background, existing.id, content)
        }
        memoryEditorOpen = false
        refreshMemoryState()
        memoryToEdit = null
        toast("Memory saved on this device.")
    }

    private fun setSemanticMemory(enabled: Boolean) {
        if (!enabled) {
            memoryManager.setSemanticRetrievalEnabled(false)
            refreshMemoryState()
            return
        }
        if (!memoryManager.isModelInstalled()) {
            toast("Download the local embedding model to enable semantic memory.")
            installEmbeddingModel()
            return
        }
        memoryManager.setSemanticRetrievalEnabled(true)
        refreshMemoryState()
        memoryManager.indexExistingAsync(background) { count ->
            runOnUiThread {
                memoryStatus = "Semantic memory ready"
                toast("Indexed " + count + " saved memories.")
            }
        }
    }

    private fun installEmbeddingModel() {
        modelDownloadProgress = 0
        memoryStatus = "Preparing local embedding model…"
        memoryManager.downloadAndIndex(background, object : MemoryManager.ModelListener {
            override fun onProgress(percent: Int) {
                runOnUiThread { if (!isDestroyed) { modelDownloadProgress = percent; memoryStatus = "Downloading local model · " + percent + "%" } }
            }
            override fun onInstalled() {
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    memoryStatus = "Model installed · indexing saved memories…"
                    refreshMemoryState()
                }
            }
            override fun onIndexed(count: Int) {
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    modelDownloadProgress = -1
                    memoryStatus = "Semantic memory ready"
                    refreshMemoryState()
                    toast("Indexed " + count + " saved memories.")
                }
            }
            override fun onError(message: String) {
                runOnUiThread {
                    modelDownloadProgress = -1
                    memoryStatus = "Model installation failed"
                    toast(message)
                }
            }
        })
    }

    private fun refreshMemoryStatus() {
        memoryManager.refreshWorkStatus(background) { status ->
            runOnUiThread { if (!isDestroyed) memoryStatus = status }
        }
    }


    private fun exportConversation(item: AppDb.Conversation) {
        val conversationName = item.title?.takeIf { it.isNotBlank() } ?: "Conversation"
        val assistantName = preferences.getString("ai_name", "Personal AI")
        val markdown = buildString {
            append("# ").append(conversationName).append("\n\n")
            db.messages(item.id, 5000).forEach { message ->
                append("## ")
                    .append(if (message.role == "user") "You" else assistantName)
                    .append("\n\n")
                    .append(message.content)
                    .append("\n\n")
            }
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_SUBJECT, conversationName)
            putExtra(Intent.EXTRA_TEXT, markdown)
        }
        startActivity(Intent.createChooser(shareIntent, "Export conversation"))
    }

    private fun handleConversationAction(action: String, item: AppDb.Conversation) {
        when (action) {
            "pin" -> db.togglePin(item.id, !item.pinned)
            "archive" -> {
                db.archive(item.id)
                if (item.id == conversationId) createReplacementChat()
            }
            "unarchive" -> db.unarchive(item.id)
            "delete" -> {
                db.deleteConversation(item.id)
                if (item.id == conversationId) createReplacementChat()
            }
            else -> if (action.startsWith("rename:")) db.rename(item.id, action.removePrefix("rename:"))
        }
        refreshChats()
    }

    private fun createReplacementChat() {
        if (agentConversationId == conversationId) stopGeneration()
        conversationId = db.createConversation()
        page = AppPage.Chat
        refreshMessages()
    }

    private fun toast(message: String) {
        if (!isDestroyed) Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        memoryBackup.onActivityResult(requestCode, resultCode, data)
    }

    override fun onDestroy() {
        hasBeenDestroyed = true
        approvalDialog?.dismiss()
        agentJob?.cancel()
        if (::agentBackend.isInitialized) agentBackend.close()
        background.shutdownNow()
        if (::embeddingEngine.isInitialized) embeddingEngine.close()
        if (::db.isInitialized) db.close()
        super.onDestroy()
    }
}

