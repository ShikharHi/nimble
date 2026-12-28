package com.personalai.app.agent.tools

import com.personalai.app.agent.model.AgentTask
import org.json.JSONObject

data class ToolParameter(
    val name: String,
    val type: String = "string",
    val description: String,
    val required: Boolean = true,
    val enumValues: List<String> = emptyList()
)

data class ToolDefinition(
    val name: String,
    val description: String,
    val parameters: List<ToolParameter> = emptyList(),
    val requiresApproval: Boolean = false
) {
    fun toOpenAiSchema(): JSONObject {
        val properties = JSONObject()
        parameters.forEach { parameter ->
            val schema = JSONObject().put("type", parameter.type).put("description", parameter.description)
            if (parameter.enumValues.isNotEmpty()) schema.put("enum", org.json.JSONArray(parameter.enumValues))
            properties.put(parameter.name, schema)
        }
        val required = org.json.JSONArray()
        parameters.filter { it.required }.forEach { required.put(it.name) }
        return JSONObject().put("type", "function").put("function",
            JSONObject().put("name", name).put("description", description)
                .put("parameters", JSONObject().put("type", "object").put("properties", properties).put("required", required).put("additionalProperties", false)))
    }
}

data class ToolContext(val task: AgentTask, val workspace: java.io.File)

interface AgentTool {
    val definition: ToolDefinition
    suspend fun execute(arguments: JSONObject, context: ToolContext): String
}
