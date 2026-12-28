package com.personalai.app.agent.tools

import com.personalai.app.agent.storage.AgentMemoryRepository
import com.personalai.app.agent.workspace.WorkspaceManager
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ListWorkspaceTool(private val workspace: WorkspaceManager) : AgentTool {
    override val definition = ToolDefinition("workspace_list", "List files and folders in the agent's private workspace.",
        listOf(ToolParameter("path", description = "Relative directory path; use . for the root.", required = false)))
    override suspend fun execute(arguments: JSONObject, context: ToolContext) =
        workspace.list(context.task.agentId, arguments.optString("path", ".")).joinToString("\n").ifBlank { "Workspace is empty." }
}
class ReadWorkspaceFileTool(private val workspace: WorkspaceManager) : AgentTool {
    override val definition = ToolDefinition("workspace_read", "Read a UTF-8 text file from the agent workspace.",
        listOf(ToolParameter("path", description = "Relative file path.")))
    override suspend fun execute(arguments: JSONObject, context: ToolContext) =
        workspace.read(context.task.agentId, arguments.getString("path"))
}
class WriteWorkspaceFileTool(private val workspace: WorkspaceManager) : AgentTool {
    override val definition = ToolDefinition("workspace_write", "Create or replace a UTF-8 text file in the private workspace. This changes local files.",
        listOf(ToolParameter("path", description = "Relative destination file path."),
            ToolParameter("content", description = "Complete UTF-8 file contents.")), requiresApproval = true)
    override suspend fun execute(arguments: JSONObject, context: ToolContext) =
        workspace.write(context.task.agentId, arguments.getString("path"), arguments.getString("content"))
}
class CreateWorkspaceDirectoryTool(private val workspace: WorkspaceManager) : AgentTool {
    override val definition = ToolDefinition("workspace_mkdir", "Create a directory inside the agent workspace.",
        listOf(ToolParameter("path", description = "Relative directory path.")), requiresApproval = true)
    override suspend fun execute(arguments: JSONObject, context: ToolContext) =
        workspace.createDirectory(context.task.agentId, arguments.getString("path"))
}
class SearchMemoryTool(private val memories: AgentMemoryRepository) : AgentTool {
    override val definition = ToolDefinition("memory_search", "Search saved personal memories relevant to the current task.",
        listOf(ToolParameter("query", description = "Words or phrase to search for.")))
    override suspend fun execute(arguments: JSONObject, context: ToolContext) =
        memories.searchAgentMemories(arguments.getString("query"), context.task.agentId).joinToString("\n").ifBlank { "No matching saved memories." }
}
class SaveMemoryTool(
    private val memories: AgentMemoryRepository,
    private val embedMemory: (String) -> FloatArray? = { null }
) : AgentTool {
    override val definition = ToolDefinition("memory_save", "Save a durable user fact or preference to local memory. Only save information the user explicitly asks to remember or clearly wants retained.",
        listOf(ToolParameter("category", description = "Short memory category.", required = false),
            ToolParameter("content", description = "One concise factual memory.")), requiresApproval = true)
    override suspend fun execute(arguments: JSONObject, context: ToolContext): String {
        val content = arguments.getString("content").trim()
        val id = memories.saveAgentMemory(context.task.agentId, arguments.optString("category", "General"), content)
        val vector = try { embedMemory(content) } catch (_: Exception) { null }
        if (vector != null) memories.setAgentMemoryEmbedding(context.task.agentId, id, content, vector)
        return "Saved local memory #$id."
    }
}
class CurrentTimeTool : AgentTool {
    override val definition = ToolDefinition("device_time", "Get the current date, time, and time zone on this device.")
    override suspend fun execute(arguments: JSONObject, context: ToolContext): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.ROOT)
        formatter.timeZone = TimeZone.getDefault()
        return formatter.format(Date())
    }
}
