package com.personalai.app.agent

import android.content.Context
import com.personalai.app.agent.device.*
import com.personalai.app.agent.model.AgentProvider
import com.personalai.app.agent.runtime.AgentRuntime
import com.personalai.app.agent.runtime.OpenAiCompatibleAgentModel
import com.personalai.app.agent.runtime.ToolApproval
import com.personalai.app.agent.storage.AgentStore
import com.personalai.app.agent.tools.*
import com.personalai.app.agent.workspace.WorkspaceManager

/** Composition root for the Kotlin-native Nimble agent backend. */
class AgentBackend(context: Context, approval: ToolApproval) : AutoCloseable {
    val store = AgentStore(context.applicationContext)
    val workspace = WorkspaceManager(context.applicationContext)
    val tools = ToolRegistry().apply {
        register(ListWorkspaceTool(workspace))
        register(ReadWorkspaceFileTool(workspace))
        register(WriteWorkspaceFileTool(workspace))
        register(CreateWorkspaceDirectoryTool(workspace))
        register(SearchMemoryTool(store))
        register(SaveMemoryTool(store))
        register(CurrentTimeTool())
        register(CalculatorTool())
        // These tools are available only after the user enables Nimble's Accessibility service.
        register(ScreenSnapshotTool())
        register(TapScreenElementTool())
        register(TypeScreenTextTool())
        register(ScrollScreenTool())
        register(LaunchAndroidAppTool())
    }
    val runtime = AgentRuntime(OpenAiCompatibleAgentModel(), store, workspace, tools, approval)

    fun provider(
        name: String, baseUrl: String, model: String, apiKey: String,
        headers: Map<String, String> = emptyMap(), temperature: Double = 0.2,
        maxTokens: Int = 2048, timeoutSeconds: Int = 90
    ) = AgentProvider(name, baseUrl, model, apiKey, headers, temperature, maxTokens, timeoutSeconds)

    override fun close() { store.close() }
}
