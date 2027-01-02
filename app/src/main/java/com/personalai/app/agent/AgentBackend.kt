package com.personalai.app.agent

import android.content.Context
import com.personalai.app.agent.device.*
import com.personalai.app.agent.model.AgentProvider
import com.personalai.app.agent.runtime.AgentRuntime
import com.personalai.app.agent.runtime.OpenAiCompatibleAgentModel
import com.personalai.app.agent.runtime.ToolApproval
import com.personalai.app.agent.storage.AgentStore
import com.personalai.app.agent.storage.AgentMemoryRepository
import com.personalai.app.agent.terminal.AndroidTerminalRunner
import com.personalai.app.agent.terminal.TerminalExecTool
import com.personalai.app.agent.tools.*
import com.personalai.app.agent.workspace.WorkspaceManager

/** Composition root for the Kotlin-native Nimble agent backend. */
class AgentBackend(
    context: Context, memoryRepository: AgentMemoryRepository, approval: ToolApproval,
    queryEmbedding: (String) -> FloatArray? = { null },
    tavilyApiKey: () -> String = { "" }
) : AutoCloseable {
    val store = AgentStore(context.applicationContext)
    val workspace = WorkspaceManager(context.applicationContext)
    val terminal = AndroidTerminalRunner(context.applicationContext, workspace)
    val tools = ToolRegistry().apply {
        register(ListWorkspaceTool(workspace))
        register(ReadWorkspaceFileTool(workspace))
        register(WriteWorkspaceFileTool(workspace))
        register(PresentUiTool())
        register(CreateWorkspaceDirectoryTool(workspace))
        register(SearchMemoryTool(memoryRepository))
        register(SaveMemoryTool(memoryRepository, queryEmbedding))
        register(CurrentTimeTool())
        register(TavilySearchTool(tavilyApiKey))
        register(TerminalExecTool(terminal))
        register(ScreenSnapshotTool())
        register(TapScreenElementTool())
        register(TypeScreenTextTool())
        register(ScrollScreenTool())
        register(LaunchAndroidAppTool())
    }
    val runtime = AgentRuntime(OpenAiCompatibleAgentModel(), store, memoryRepository, workspace, tools, approval, queryEmbedding = queryEmbedding)

    fun provider(
        name: String, baseUrl: String, model: String, apiKey: String,
        headers: Map<String, String> = emptyMap(), temperature: Double = 0.2,
        maxTokens: Int = 2048, timeoutSeconds: Int = 90, systemPrompt: String = ""
    ) = AgentProvider(name, baseUrl, model, apiKey, headers, temperature, maxTokens, timeoutSeconds, systemPrompt)

    override fun close() { store.close() }
}
