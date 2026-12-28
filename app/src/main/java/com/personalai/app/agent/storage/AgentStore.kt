package com.personalai.app.agent.storage

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Durable local history for agent tasks, tool calls, and agent-scoped memories. */
class AgentStore(context: Context) : SQLiteOpenHelper(context, "nimble_agent.db", null, 1) {
    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE agent_tasks (id TEXT PRIMARY KEY, agent_id TEXT NOT NULL DEFAULT 'default', conversation_id TEXT NOT NULL, user_message TEXT NOT NULL, status TEXT NOT NULL, answer TEXT NOT NULL DEFAULT '', created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX agent_tasks_conversation_idx ON agent_tasks(agent_id, conversation_id, created_at)")
        db.execSQL("CREATE TABLE agent_events (id INTEGER PRIMARY KEY AUTOINCREMENT, task_id TEXT NOT NULL REFERENCES agent_tasks(id) ON DELETE CASCADE, kind TEXT NOT NULL, payload TEXT NOT NULL, created_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX agent_events_task_idx ON agent_events(task_id, id)")
        db.execSQL("CREATE TABLE agent_memories (id INTEGER PRIMARY KEY AUTOINCREMENT, agent_id TEXT NOT NULL DEFAULT 'default', category TEXT NOT NULL, content TEXT NOT NULL, pinned INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX agent_memories_scope_idx ON agent_memories(agent_id, category, updated_at)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { /* additive migrations */ }
    fun createTask(id: String, agentId: String, conversationId: String, prompt: String, now: Long = System.currentTimeMillis()) {
        writableDatabase.insertOrThrow("agent_tasks", null, ContentValues().apply {
            put("id", id); put("agent_id", agentId); put("conversation_id", conversationId); put("user_message", prompt)
            put("status", "running"); put("created_at", now); put("updated_at", now)
        })
    }
    fun updateTask(id: String, status: String, answer: String = "", now: Long = System.currentTimeMillis()) {
        writableDatabase.update("agent_tasks", ContentValues().apply {
            put("status", status); put("answer", answer); put("updated_at", now)
        }, "id=?", arrayOf(id))
    }
    fun appendEvent(taskId: String, kind: String, payload: String, now: Long = System.currentTimeMillis()) {
        writableDatabase.insertOrThrow("agent_events", null, ContentValues().apply {
            put("task_id", taskId); put("kind", kind); put("payload", payload); put("created_at", now)
        })
    }
    fun saveMemory(agentId: String, category: String, content: String): Long {
        require(content.isNotBlank() && content.length <= 2000) { "Memory must contain 1–2,000 characters." }
        val normalizedCategory = category.take(40).ifBlank { "General" }
        val cleanContent = content.trim()
        readableDatabase.query("agent_memories", arrayOf("id"), "agent_id=? AND category=? AND content=?",
            arrayOf(agentId, normalizedCategory, cleanContent), null, null, null, "1").use {
            if (it.moveToFirst()) return it.getLong(0)
        }
        val now = System.currentTimeMillis()
        return writableDatabase.insertOrThrow("agent_memories", null, ContentValues().apply {
            put("agent_id", agentId); put("category", normalizedCategory); put("content", cleanContent)
            put("created_at", now); put("updated_at", now)
        })
    }
    fun searchMemories(query: String, agentId: String = "default", limit: Int = 8): List<String> {
        val rows = mutableListOf<String>()
        readableDatabase.query("agent_memories", arrayOf("category", "content"),
            "agent_id=? AND (content LIKE ? OR category LIKE ?)",
            arrayOf(agentId, "%${query.take(100)}%", "%${query.take(100)}%"),
            null, null, "pinned DESC, updated_at DESC", limit.coerceIn(1, 20).toString()
        ).use { while (it.moveToNext()) rows += "- [${it.getString(0)}] ${it.getString(1)}" }
        return rows
    }
    fun recentMessages(conversationId: String, agentId: String = "default", limit: Int = 24): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()
        readableDatabase.query("agent_tasks", arrayOf("user_message", "answer"),
            "agent_id=? AND conversation_id=? AND status='completed'", arrayOf(agentId, conversationId),
            null, null, "created_at ASC", limit.coerceIn(1, 50).toString()
        ).use {
            while (it.moveToNext()) {
                rows += "user" to it.getString(0)
                if (it.getString(1).isNotBlank()) rows += "assistant" to it.getString(1)
            }
        }
        return rows
    }
}
