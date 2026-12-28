package com.personalai.app.agent.storage

/** Shared app-memory and conversation-context boundary used by the agent runtime and UI. */
interface AgentMemoryRepository {
    fun saveAgentMemory(agentId: String, category: String, content: String): Long
    fun searchAgentMemories(query: String, agentId: String, limit: Int = 8): List<String>
    fun recentConversationMessages(conversationId: String, limit: Int = 24): List<Pair<String, String>>
    fun buildAgentContext(query: String, agentId: String, conversationId: String, queryEmbedding: FloatArray? = null): String
}
