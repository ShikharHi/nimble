package com.personalai.app.agent.storage

/** Shared app-memory boundary used by agent tools and the Memory screens. */
interface AgentMemoryRepository {
    fun saveAgentMemory(agentId: String, category: String, content: String): Long
    fun searchAgentMemories(query: String, agentId: String, limit: Int = 8): List<String>
}
