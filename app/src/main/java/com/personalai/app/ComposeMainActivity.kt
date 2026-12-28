package com.personalai.app

import android.os.Bundle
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
import com.personalai.app.chat.ChatController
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

private enum class AppPage { Chat, Conversations, Memory, Providers, Settings }
private data class UiMessage(val id: Long, val role: String, val content: String)
private data class ProviderDraft(
    val id: String,
    val name: String,
    val baseUrl: String,
    val model: String,
    val token: String,
    val systemPrompt: String,
    val headers: String,
    val temperature: String = "0.7",
    val maxTokens: String = "1200",
    val timeoutSeconds: String = "90"
)

class ComposeMainActivity : ComponentActivity() {
    private lateinit var db: AppDb
    private lateinit var preferences: AppPreferences
    private lateinit var providerRepository: ProviderRepository
    private lateinit var embeddingEngine: LocalEmbeddingEngine
    private lateinit var memoryManager: MemoryManager
    private lateinit var memoryBackup: MemoryBackupController
    private lateinit var chatController: ChatController
    private val background: ExecutorService = Executors.newFixedThreadPool(3)

    private var page by mutableStateOf(AppPage.Chat)
    private var conversationId by mutableStateOf("")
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
    private var isGenerating by mutableStateOf(false)
    private var isStreaming by mutableStateOf(false)
    private var streamText by mutableStateOf("")
    private var statusText by mutableStateOf("")
    private var inlineError by mutableStateOf("")
    private var providerRevision by mutableIntStateOf(0)
    private var memoryRevision by mutableIntStateOf(0)
    private var memoryStatus by mutableStateOf("Your personal context is stored on this device.")
    private var modelDownloadProgress by mutableIntStateOf(-1)
    private var providerDraft by mutableStateOf<ProviderDraft?>(null)
    private var providerToDelete by mutableStateOf<ApiConfig?>(null)
    private var memoryEditorOpen by mutableStateOf(false)
    private var memoryToEdit by mutableStateOf<AppDb.Memory?>(null)
    private var clearMemoryConfirm by mutableStateOf(false)
    private var semanticSuggestionOpen by mutableStateOf(false)
    private var semanticSuggestionMessage by mutableStateOf("")
    private var hasBeenDestroyed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        preferences = AppPreferences(this)
        lightTheme = preferences.getBoolean("light_theme", false)
        db = AppDb(this)
        providerRepository = ProviderRepository(db, SecretStore(this), preferences)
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
        val existing = db.conversations(false)
        conversationId = existing.firstOrNull()?.id ?: db.createConversation()
        chatController = ChatController(
            db, OpenAiClient(), embeddingEngine, preferences, background,
            { action -> runOnUiThread(action) },
            object : ChatController.Listener {
                override fun isConversationVisible(id: String): Boolean = !hasBeenDestroyed && id == conversationId
                override fun onStateChanged(preparing: Boolean, generating: Boolean) {
                    isPreparing = preparing
                    isGenerating = generating
                }
                override fun onStatus(status: String) { statusText = status }
                override fun onToast(message: String) = toast(message)
                override fun onSemanticMemorySuggestion(lastUserMessage: String) {
                    semanticSuggestionMessage = lastUserMessage
                    semanticSuggestionOpen = true
                }
                override fun onAssistantStarted() {
                    inlineError = ""
                    streamText = ""
                    isStreaming = true
                }
                override fun onAssistantText(fullText: String) { streamText = fullText }
                override fun onAssistantCompleted(content: String, messageId: Long) {
                    isStreaming = false
                    streamText = ""
                    refreshMessages()
                    refreshChats()
                }
                override fun onAssistantEmpty() {
                    isStreaming = false
                    streamText = ""
                    inlineError = "The provider returned an empty response."
                }
                override fun onAssistantFailed(partialContent: String, messageId: Long, error: String) {
                    isStreaming = false
                    streamText = ""
                    refreshMessages()
                    inlineError = if (partialContent.isBlank()) "Request failed: " + error else ""
                }
                override fun onScrollToBottom() { /* LazyColumn follows the latest item. */ }
                override fun onQueueMemoryExtraction(config: ApiConfig, targetConversation: String) {
                    memoryManager.scheduleExtraction(config, targetConversation)
                    if (memoryManager.isAutomaticSaveEnabled()) memoryStatus = "Memory update queued in the background."
                }
                override fun onTitleRefresh() {
                    refreshChats()
                    conversationTitle = db.conversationTitle(conversationId)
                }
            }
        )
        refreshChats()
        refreshMessages()
        setContent {
            PersonalAiComposeTheme(lightTheme = lightTheme) {
                PersonalAiApp(
                    page = page,
                    title = pageTitle(),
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
                    messages = messages,
                    isPreparing = isPreparing,
                    isGenerating = isGenerating,
                    isStreaming = isStreaming,
                    streamText = streamText,
                    statusText = statusText,
                    inlineError = inlineError,
                    drawerOpen = drawerOpen,
                    lightTheme = lightTheme,
                    onDrawerChange = { drawerOpen = it },
                    onPageChange = { page = it; drawerOpen = false; refreshChats(); if (it == AppPage.Providers) refreshProviderState(); if (it == AppPage.Memory) { refreshMemoryState(); refreshMemoryStatus() } },
                    onNewChat = { createNewChat() },
                    onOpenConversation = { openConversation(it) },
                    onSend = { sendMessage(it) },
                    onStop = { stopGeneration() },
                    onOpenProviders = { page = AppPage.Providers; drawerOpen = false; refreshProviderState() },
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
                    onSaveMemory = { category, content, target ->
                        saveMemory(category, content, target)
                    },
                    onMemoryRecallChange = { memoryManager.setRecallEnabled(it); refreshMemoryState() },
                    onAutomaticSaveChange = { memoryManager.setAutomaticSaveEnabled(it); refreshMemoryState() },
                    onSemanticChange = { enabled -> setSemanticMemory(enabled) },
                    onInstallModel = { installEmbeddingModel() },
                    onRemoveModel = { memoryManager.removeModel(); refreshMemoryState(); toast("Local model removed. Keyword recall remains available.") },
                    onExportMemory = { memoryBackup.exportMemories() },
                    onImportMemory = { memoryBackup.importMemories() },
                    onClearMemory = { clearMemoryConfirm = true },
                    onConversationAction = { action, item -> handleConversationAction(action, item) },
                    onSearchResult = { result -> openConversation(result.conversationId) },
                    onSearchQuery = { query -> db.searchMessageResults(query) },
                    onRefreshMemoryStatus = { refreshMemoryStatus() },
                    providerRevision = providerRevision,
                    memoryRevision = memoryRevision,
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
                    onDismissSemanticSuggestion = { semanticSuggestionOpen = false; chatController.dismissSemanticMemorySuggestion() },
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
        providerRevision++
    }

    private fun refreshMemoryState() {
        if (!::db.isInitialized || !::memoryManager.isInitialized) return
        memoryItems = db.memories(null)
        memoryRecallEnabled = preferences.getBoolean("memory_enabled", true)
        automaticMemoryEnabled = memoryManager.isAutomaticSaveEnabled()
        semanticMemoryEnabled = memoryManager.isSemanticRetrievalEnabled()
        embeddingModelInstalled = memoryManager.isModelInstalled()
        memoryRevision++
    }

    private fun refreshChats() {
        if (!::db.isInitialized) return
        chats = db.conversations(true)
        conversationTitle = db.conversationTitle(conversationId).ifBlank { "New conversation" }
    }

    private fun refreshMessages() {
        if (!::db.isInitialized || conversationId.isBlank()) return
        messages.clear()
        db.messages(conversationId, 100).forEach { message ->
            messages.add(UiMessage(message.id, message.role, message.content))
        }
        refreshChats()
    }

    private fun createNewChat() {
        if (chatController.isGenerating || chatController.isPreparing) {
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

    private fun openConversation(id: String) {
        conversationId = id
        page = AppPage.Chat
        inlineError = ""
        isPreparing = chatController.isPreparing
        isGenerating = chatController.isGenerating
        isStreaming = chatController.isGeneratingForConversation(id)
        streamText = if (isStreaming) chatController.currentDraftText() else ""
        statusText = if (isStreaming) "Thinking…" else ""
        refreshMessages()
        drawerOpen = false
    }

    private fun sendMessage(raw: String) {
        val value = raw.trim()
        if (value.isEmpty()) return
        if (chatController.isPreparing || chatController.isGenerating) {
            toast("Wait for the current response to finish.")
            return
        }
        val config = try { providerRepository.activeConfig() } catch (error: Exception) {
            toast("Could not read the saved provider token.")
            null
        }
        if (config == null || config.baseUrl.isNullOrBlank() || config.model.isNullOrBlank() || config.token.isNullOrBlank()) {
            toast("Connect a model provider before sending a message.")
            page = AppPage.Providers
            return
        }
        db.addMessage(conversationId, "user", value)
        refreshMessages()
        inlineError = ""
        try {
            PersonalizationBuilder.apply(config, preferences)
            chatController.generate(config, conversationId)
        } catch (error: Exception) {
            toast(error.message ?: "Could not start the request.")
        }
    }

    private fun stopGeneration() {
        chatController.stop()
        refreshMessages()
    }

    private fun openProviderEditor(config: ApiConfig?) {
        if (config == null) {
            providerDraft = ProviderDraft(UUID.randomUUID().toString(), "My provider", "", "", "", "", "")
            return
        }
        val token = try { providerRepository.readToken(config.id) } catch (error: Exception) {
            toast("Could not read the saved token.")
            return
        }
        providerDraft = ProviderDraft(
            config.id, config.name ?: "", config.baseUrl ?: "", config.model ?: "",
            token ?: "", config.systemPrompt ?: "", config.headers ?: "",
            config.temperature.toString(), config.maxTokens.toString(), config.timeoutSeconds.toString()
        )
    }

    private fun saveProvider(draft: ProviderDraft) {
        if (draft.name.isBlank() || draft.baseUrl.isBlank() || draft.model.isBlank() || draft.token.isBlank()) {
            toast("Name, API URL, model ID, and token are required.")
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
        }
        try {
            providerRepository.save(config)
            if (providerRepository.activeId().isBlank() || providerRepository.activeId() == config.id) {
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
        val token = try { providerRepository.readToken(config.id) } catch (_: Exception) { "" }
        testProvider(ProviderDraft(config.id, config.name ?: "", config.baseUrl ?: "", config.model ?: "", token, config.systemPrompt ?: "", config.headers ?: ""))
    }

    private fun testProvider(draft: ProviderDraft) {
        if (draft.baseUrl.isBlank() || draft.model.isBlank() || draft.token.isBlank()) {
            toast("Enter the API URL, model ID, and token first.")
            return
        }
        val config = ApiConfig().apply {
            id = draft.id; name = draft.name; baseUrl = draft.baseUrl; model = draft.model
            token = draft.token; systemPrompt = draft.systemPrompt; headers = draft.headers
            timeoutSeconds = (draft.timeoutSeconds.toIntOrNull() ?: 90).coerceIn(5, 300)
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
                memoryRevision++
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
        chatController.cancelForConversation(conversationId)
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
        if (::chatController.isInitialized) chatController.close()
        background.shutdownNow()
        if (::embeddingEngine.isInitialized) embeddingEngine.close()
        if (::db.isInitialized) db.close()
        super.onDestroy()
    }
}

@Composable
private fun PersonalAiComposeTheme(lightTheme: Boolean, content: @Composable () -> Unit) {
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
private fun PersonalAiApp(
    page: AppPage, title: String, modelSummary: String,
    chats: List<AppDb.Conversation>, providers: List<ApiConfig>, activeProviderId: String,
    memoryItems: List<AppDb.Memory>, memoryRecallEnabled: Boolean, automaticMemoryEnabled: Boolean,
    semanticMemoryEnabled: Boolean, embeddingModelInstalled: Boolean, memoryStatus: String,
    modelDownloadProgress: Int, conversationId: String, messages: List<UiMessage>,
    isPreparing: Boolean, isGenerating: Boolean, isStreaming: Boolean, streamText: String,
    statusText: String, inlineError: String, drawerOpen: Boolean, lightTheme: Boolean,
    onDrawerChange: (Boolean) -> Unit, onPageChange: (AppPage) -> Unit,
    onNewChat: () -> Unit, onOpenConversation: (String) -> Unit, onSend: (String) -> Unit,
    onStop: () -> Unit, onOpenProviders: () -> Unit,
    onSaveSettings: (String, String, String, Boolean, Boolean) -> Unit,
    onEditProvider: (ApiConfig?) -> Unit, onActivateProvider: (ApiConfig) -> Unit,
    onTestProvider: (ProviderDraft) -> Unit, onTestProviderConfig: (ApiConfig) -> Unit,
    onDeleteProvider: (ApiConfig) -> Unit,
    onAddMemory: () -> Unit, onEditMemory: (AppDb.Memory) -> Unit,
    onPinMemory: (AppDb.Memory) -> Unit, onDeleteMemory: (AppDb.Memory) -> Unit,
    onSaveMemory: (String, String, String) -> Unit,
    onMemoryRecallChange: (Boolean) -> Unit, onAutomaticSaveChange: (Boolean) -> Unit,
    onSemanticChange: (Boolean) -> Unit, onInstallModel: () -> Unit, onRemoveModel: () -> Unit,
    onExportMemory: () -> Unit, onImportMemory: () -> Unit, onClearMemory: () -> Unit,
    onConversationAction: (String, AppDb.Conversation) -> Unit,
    onSearchResult: (AppDb.SearchResult) -> Unit, onSearchQuery: (String) -> List<AppDb.SearchResult>,
    onRefreshMemoryStatus: () -> Unit,
    providerRevision: Int, memoryRevision: Int,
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
                    modelSummary = modelSummary,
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
                        busy = isPreparing || isGenerating,
                        onSend = { val text = draft.trim(); if (text.isNotEmpty()) { onSend(text); draft = "" } },
                        onStop = onStop
                    )
                }
            }
        ) { padding ->
            when (page) {
                AppPage.Chat -> ChatPage(
                    messages = messages, isStreaming = isStreaming, streamText = streamText,
                    isPreparing = isPreparing, statusText = statusText, inlineError = inlineError,
                    onPrompt = onSend, modifier = Modifier.padding(padding)
                )
                AppPage.Conversations -> ConversationsPage(
                    chats, conversationId, onOpenConversation, onConversationAction,
                    onSearchResult, onSearchQuery = { query -> onSearchQuery(query) }, modifier = Modifier.padding(padding)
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
                AppPage.Settings -> SettingsPage(
                    onSave = onSaveSettings, onProviders = onOpenProviders,
                    onMemory = { onPageChange(AppPage.Memory) },
                    lightTheme = lightTheme, modifier = Modifier.padding(padding)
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
    modelSummary: String, onNewChat: () -> Unit, onOpenConversation: (String) -> Unit,
    onPageChange: (AppPage) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)) {
                Text("✦", Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = MaterialTheme.colorScheme.primary, fontSize = 22.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Personal AI", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text("Private · on your device", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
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
private fun ChatPage(
    messages: List<UiMessage>, isStreaming: Boolean, streamText: String,
    isPreparing: Boolean, statusText: String, inlineError: String,
    onPrompt: (String) -> Unit, modifier: Modifier = Modifier
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(messages.size, streamText) {
        if (messages.isNotEmpty() || isStreaming) listState.animateScrollToItem(
            (messages.size + if (isStreaming) 1 else 0).coerceAtLeast(0)
        )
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
            Text("Ask anything. Your chats and personal memory stay on this device.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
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
                MessageRow(message)
            }
            if (isStreaming) {
                item(key = "streaming-assistant") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Personal AI", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        if (streamText.isBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Thinking…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            }
                        } else {
                            SelectionContainer { Text(streamText, fontSize = 15.sp, lineHeight = 24.sp) }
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
private fun MessageRow(message: UiMessage) {
    if (message.role == "user") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Personal AI", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            SelectionContainer { Text(message.content, fontSize = 15.sp, lineHeight = 24.sp) }
        }
    }
}

@Composable
private fun ChatComposer(
    value: String, onValueChange: (String) -> Unit, busy: Boolean,
    onSend: () -> Unit, onStop: () -> Unit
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
                        placeholder = { Text("Message Personal AI…", color = MaterialTheme.colorScheme.onSurfaceVariant) },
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
                        Text("Private · stored locally", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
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
private fun ConversationsPage(
    chats: List<AppDb.Conversation>,
    currentId: String,
    onOpen: (String) -> Unit,
    onAction: (String, AppDb.Conversation) -> Unit,
    onSearchResult: (AppDb.SearchResult) -> Unit,
    onSearchQuery: (String) -> List<AppDb.SearchResult>,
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
                    onAction = onAction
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
    onOpen: () -> Unit, onAction: (String, AppDb.Conversation) -> Unit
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

@Composable
private fun ProvidersPage(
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
            items(providers, key = { it.id }) { config ->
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

@Composable
private fun SettingsPage(
    onSave: (String, String, String, Boolean, Boolean) -> Unit,
    onProviders: () -> Unit, onMemory: () -> Unit, lightTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { AppPreferences(context) }
    var assistantName by remember { mutableStateOf(prefs.getString("ai_name", "Personal AI")) }
    var preferredName by remember { mutableStateOf(prefs.getString("preferred_name", "")) }
    var personality by remember { mutableStateOf(prefs.getString("personality", "Helpful, honest, warm, and conversational.")) }
    var detailed by remember { mutableStateOf(prefs.getBoolean("detailed_responses", false)) }
    var light by remember { mutableStateOf(lightTheme) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("Personalize your assistant", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
        Text("Choose how your AI looks and responds.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp, bottom = 18.dp))
        FormSection("Assistant")
        OutlinedTextField(assistantName, { assistantName = it }, label = { Text("Assistant name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(preferredName, { preferredName = it }, label = { Text("Your preferred name (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(personality, { personality = it }, label = { Text("Personality and instructions") }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 6)
        SettingSwitch("Detailed responses", "Prefer more complete explanations.", detailed) { detailed = it }
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        FormSection("Appearance")
        SettingSwitch("Light theme", "Use a brighter interface.", light) { light = it }
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        FormSection("App")
        SettingsLink("Model providers", "Manage API connections and models", Icons.Default.Tune, onProviders)
        SettingsLink("Personal memory", "View and manage saved memories", Icons.Default.Memory, onMemory)
        Spacer(Modifier.height(22.dp))
        Button(onClick = { onSave(assistantName.ifBlank { "Personal AI" }, preferredName, personality, detailed, light) }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
            Text("Save settings")
        }
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun MemoryPage(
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
    val categories = listOf("All") + memories.map { it.category }.distinct()
    var category by remember { mutableStateOf("All") }
    val filtered = memories.filter { it.content.contains(query, true) || it.category.contains(query, true) }
    val shown = filtered.filter { category == "All" || it.category == category }
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Your personal context", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text("Saved securely on this device", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            FilledTonalButton(onClick = onAdd) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("Add") }
        }
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Search memories") }, leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(14.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.take(4).forEach { cat -> FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, fontSize = 11.sp) }) }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
            items(shown, key = { it.id }) { memory -> MemoryCard(memory, onEdit, onPin, onDelete) }
            if (shown.isEmpty()) item { EmptyState("No saved memories", "Add a fact or preference you want the assistant to remember.") }
        }
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))) {
            Column(Modifier.padding(14.dp)) {
                FormSection("Memory settings")
                SettingSwitch("Use personal memory", "Recall relevant facts in new responses.", recall, onRecall)
                SettingSwitch("Automatically save useful details", "Extract memories in the background after chats.", automatic, onAutoSave)
                SettingSwitch("Semantic retrieval", "Find related memories by meaning with a local model.", semantic, onSemantic)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (modelInstalled) "Local embedding model installed" else "Local embedding model not installed", fontSize = 12.sp)
                        Text(if (modelInstalled) "Runs on this phone; no cloud embedding API." else "Optional download · about 23 MB", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    }
                    TextButton(onClick = if (modelInstalled) onRemove else onInstall) { Text(if (modelInstalled) "Remove" else "Install") }
                }
                if (downloadProgress >= 0) {
                    LinearProgressIndicator(progress = { downloadProgress / 100f }, modifier = Modifier.fillMaxWidth())
                    Text("Downloading local model · $downloadProgress%", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(statusText.ifBlank { "Memory processing runs in the background." }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onExport) { Text("Export") }
                    TextButton(onClick = onImport) { Text("Import") }
                    TextButton(onClick = onClear, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Clear all") }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun MemoryCard(memory: AppDb.Memory, onEdit: (AppDb.Memory) -> Unit, onPin: (AppDb.Memory) -> Unit, onDelete: (AppDb.Memory) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))) {
        Column(Modifier.fillMaxWidth().padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(memory.category, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IconButton(onClick = { onPin(memory) }, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.PushPin, "Pin memory", tint = if (memory.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp)) }
                IconButton(onClick = { onEdit(memory) }, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.Edit, "Edit memory", modifier = Modifier.size(17.dp)) }
                IconButton(onClick = { onDelete(memory) }, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.Delete, "Delete memory", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp)) }
            }
            Text(memory.content, fontSize = 14.sp, lineHeight = 21.sp)
        }
    }
}

@Composable
private fun ProviderEditorDialog(draft: ProviderDraft, onDismiss: () -> Unit, onSave: (ProviderDraft) -> Unit, onTest: (ProviderDraft) -> Unit) {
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
                    DraftField("Timeout (seconds)", value.timeoutSeconds, keyboard = KeyboardType.Number) { value = value.copy(timeoutSeconds = it) }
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
private fun MemoryEditorDialog(memory: AppDb.Memory?, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var category by remember(memory?.id) { mutableStateOf(memory?.category ?: "Personal") }
    var content by remember(memory?.id) { mutableStateOf(memory?.content ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (memory == null) "Add memory" else "Edit memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
private fun SettingSwitch(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsLink(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title, fontSize = 14.sp) },
        supportingContent = { Text(subtitle, fontSize = 11.sp) },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}

@Composable
private fun FormSection(title: String) {
    Text(title.uppercase(), color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 9.dp))
}

@Composable
private fun EmptyState(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}
