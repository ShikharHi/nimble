package com.personalai.app.agent.tools

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

class ToolRegistry(tools: List<AgentTool> = emptyList()) {
    private val registered = ConcurrentHashMap<String, AgentTool>()

    init { tools.forEach(::register) }

    fun register(tool: AgentTool) {
        require(tool.definition.name.matches(Regex("[a-zA-Z0-9_]{2,64}"))) { "Invalid tool name." }
        check(registered.putIfAbsent(tool.definition.name, tool) == null) { "Tool already registered: ${tool.definition.name}" }
    }

    fun get(name: String): AgentTool? = registered[name]
    fun definitions(): List<AgentTool> = registered.values.sortedBy { it.definition.name }
    fun openAiTools(): JSONArray = JSONArray().also { array -> definitions().forEach { array.put(it.definition.toOpenAiSchema()) } }
}
