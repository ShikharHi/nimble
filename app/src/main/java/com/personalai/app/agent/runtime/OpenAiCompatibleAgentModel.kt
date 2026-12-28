package com.personalai.app.agent.runtime

import com.personalai.app.agent.model.AgentMessage
import com.personalai.app.agent.model.AgentModelTurn
import com.personalai.app.agent.model.AgentProvider
import com.personalai.app.agent.model.AgentToolCall
import com.personalai.app.agent.tools.ToolRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class OpenAiCompatibleAgentModel {
    suspend fun complete(provider: AgentProvider, messages: List<AgentMessage>, tools: ToolRegistry): AgentModelTurn =
        withContext(Dispatchers.IO) {
            val payload = JSONObject()
                .put("model", provider.model)
                .put("messages", JSONArray().also { array -> messages.forEach { array.put(it.toJson()) } })
                .put("temperature", provider.temperature)
                .put("max_tokens", provider.maxTokens)
                .put("tool_choice", "auto")
                .put("tools", tools.openAiTools())
            val connection = (URL(provider.chatCompletionsUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = provider.timeoutSeconds.coerceIn(10, 300) * 1000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                if (provider.apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer ${provider.apiKey}")
                provider.headers.forEach { (key, value) ->
                    require(key.matches(Regex("[A-Za-z0-9-]{1,64}"))) { "Invalid provider header name." }
                    require(!key.equals("Authorization", true)) { "Authorization header is managed securely." }
                    setRequestProperty(key, value)
                }
            }
            try {
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty().take(2_000_000)
                if (status !in 200..299) {
                    val message = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
                    throw IllegalStateException(message?.takeIf(String::isNotBlank) ?: "Provider request failed (HTTP $status).")
                }
                val choice = JSONObject(body).getJSONArray("choices").getJSONObject(0)
                val message = choice.getJSONObject("message")
                val calls = mutableListOf<AgentToolCall>()
                val rawCalls = message.optJSONArray("tool_calls") ?: JSONArray()
                for (i in 0 until rawCalls.length()) {
                    val call = rawCalls.getJSONObject(i)
                    val function = call.getJSONObject("function")
                    val rawArgs = function.optString("arguments", "{}")
                    calls += AgentToolCall(call.optString("id"), function.getString("name"), JSONObject(rawArgs))
                }
                AgentModelTurn(message.optString("content"), calls, choice.optString("finish_reason"))
            } finally {
                connection.disconnect()
            }
        }
}
