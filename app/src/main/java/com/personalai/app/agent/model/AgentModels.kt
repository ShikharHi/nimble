package com.personalai.app.agent.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class AgentProvider(
    val name: String, val baseUrl: String, val model: String, val apiKey: String,
    val headers: Map<String, String> = emptyMap(), val temperature: Double = 0.2,
    val maxTokens: Int = 2048, val timeoutSeconds: Int = 90,
    val systemPrompt: String = ""
) {
    private val localEndpoint = baseUrl.startsWith("http://127.0.0.1") || baseUrl.startsWith("http://localhost")
    init {
        require(baseUrl.startsWith("https://") || localEndpoint) { "Provider URL must use HTTPS (HTTP is allowed only for localhost)." }
        require(model.isNotBlank()) { "A model is required." }
        require(apiKey.isNotBlank() || localEndpoint) { "A provider API key is required for remote providers." }
    }
    val chatCompletionsUrl: String
        get() = baseUrl.trimEnd('/').let { if (it.endsWith("/chat/completions")) it else "$it/chat/completions" }
}
data class AgentTask(
    val id: String = UUID.randomUUID().toString(), val agentId: String = "default",
    val conversationId: String, val userMessage: String,
    val createdAt: Long = System.currentTimeMillis()
)
data class AgentToolCall(val id: String, val name: String, val arguments: JSONObject) {
    fun toJson() = JSONObject().put("id", id).put("type", "function")
        .put("function", JSONObject().put("name", name).put("arguments", arguments.toString()))
}
data class AgentModelTurn(val text: String = "", val toolCalls: List<AgentToolCall> = emptyList(), val finishReason: String? = null)
data class AgentMessage(val role: String, val content: String, val toolCallId: String? = null,
                        val toolName: String? = null, val toolCalls: List<AgentToolCall> = emptyList()) {
    fun toJson() = JSONObject().put("role", role).put("content", content).also {
        toolCallId?.let { id -> it.put("tool_call_id", id) }
        toolName?.let { name -> it.put("name", name) }
        if (toolCalls.isNotEmpty()) it.put("tool_calls", JSONArray().also { array -> toolCalls.forEach { call -> array.put(call.toJson()) } })
    }
}
sealed interface AgentEvent {
    data class Thinking(val step: Int) : AgentEvent
    data class ToolRequested(val call: AgentToolCall, val requiresApproval: Boolean) : AgentEvent
    data class AwaitingApproval(val call: AgentToolCall) : AgentEvent
    data class ToolStarted(val call: AgentToolCall) : AgentEvent
    data class ToolCompleted(val call: AgentToolCall, val output: String) : AgentEvent
    data class ToolFailed(val call: AgentToolCall, val error: String) : AgentEvent
    data class Completed(val answer: String, val steps: Int) : AgentEvent
    data class Failed(val message: String) : AgentEvent
}
data class AgentRunResult(val answer: String, val steps: Int, val taskId: String)
