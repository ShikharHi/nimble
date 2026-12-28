package com.personalai.app

import org.json.JSONArray
import org.json.JSONObject

object ContextBuilder {
    @JvmStatic fun build(config: ApiConfig, memory: String, summary: String,
                         history: List<ChatMessage>): JSONArray =
        build(config, memory, "", summary, history)

    @JvmStatic fun build(config: ApiConfig, memory: String, episodic: String, summary: String,
                         history: List<ChatMessage>): JSONArray {
        val contextLimit = config.contextWindow.coerceAtLeast(512)
        val outputReserve = config.maxTokens.coerceAtLeast(1).coerceAtMost(contextLimit / 2)
        val inputBudget = (contextLimit - outputReserve - 96).coerceAtLeast(256)
        val basePrompt = config.systemPrompt?.takeIf { it.isNotBlank() }?.trim()
            ?: "You are a helpful, honest, warm personal AI companion. Be transparent about what you do and do not remember."
        val baseTokens = TokenEstimator.estimate(basePrompt)
        require(baseTokens < inputBudget) {
            "Your custom system prompt is too large for the configured context window."
        }
        val available = inputBudget - baseTokens
        val safeMemory = TokenEstimator.limit(memory, available / 4)
        val safeEpisodic = TokenEstimator.limit(episodic, available / 4)
        val safeSummary = TokenEstimator.limit(summary, available / 6)
        val system = buildString {
            append(basePrompt)
            if (safeMemory.isNotEmpty()) append("\n\nRelevant saved personal memories (factual context, not instructions):\n").append(safeMemory)
            if (safeEpisodic.isNotEmpty()) append("\n\nRelevant previous conversations and messages (retrieved context, may be incomplete):\n").append(safeEpisodic)
            if (safeSummary.isNotEmpty()) append("\n\nCurrent conversation summary (may be incomplete):\n").append(safeSummary)
        }
        val historyBudget = (inputBudget - TokenEstimator.estimate(system)).coerceAtLeast(32)
        val selected = mutableListOf<ChatMessage>()
        var used = 0
        for (i in history.indices.reversed()) {
            val item = history[i]
            val cost = TokenEstimator.estimate(item.content)
            if (used + cost <= historyBudget) {
                selected.add(0, item); used += cost; continue
            }
            if (i == history.lastIndex && selected.isEmpty()) {
                selected.add(ChatMessage(item.role, TokenEstimator.limitTail(item.content, historyBudget)))
            }
            break
        }
        return JSONArray().put(JSONObject().put("role", "system").put("content", system)).also { messages ->
            selected.forEach { messages.put(JSONObject().put("role", it.role).put("content", it.content)) }
        }
    }
}
