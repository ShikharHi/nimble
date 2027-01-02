package com.personalai.app

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject
import org.json.JSONArray
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.sqrt
import com.personalai.app.agent.storage.AgentMemoryRepository

/**
 * Kotlin-owned local persistence. The database name is preserved and schema upgrades are additive
 * so conversations, providers, memories, and their optional vectors survive app upgrades.
 */
class AppDb(context: Context) : SQLiteOpenHelper(context.applicationContext, "personal_ai.db", null, 6), AgentMemoryRepository {
    class Conversation {
        @JvmField var id: String = ""
        @JvmField var title: String = ""
        @JvmField var summary: String = ""
        @JvmField var pinned: Boolean = false
        @JvmField var archived: Boolean = false
        @JvmField var updatedAt: Long = 0L
    }

    class SearchResult(
        @JvmField val messageId: Long,
        @JvmField val conversationId: String,
        @JvmField val conversationTitle: String,
        @JvmField val role: String,
        @JvmField val content: String
    )

    class Memory {
        @JvmField var id: Long = 0L
        @JvmField var category: String = "Other"
        @JvmField var content: String = ""
        @JvmField var sourceId: String = ""
        @JvmField var pinned: Boolean = false
        @JvmField var embedding: ByteArray? = null
    }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE conversations (id TEXT PRIMARY KEY, title TEXT NOT NULL, summary TEXT NOT NULL DEFAULT '', pinned INTEGER NOT NULL DEFAULT 0, archived INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL, embedding BLOB)")
        db.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, conversation_id TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE, role TEXT NOT NULL, content TEXT NOT NULL, created_at INTEGER NOT NULL, artifact_paths TEXT NOT NULL DEFAULT '[]', inline_ui_spec TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE INDEX messages_conversation_idx ON messages(conversation_id, id)")
        db.execSQL("CREATE TABLE memories (id INTEGER PRIMARY KEY AUTOINCREMENT, category TEXT NOT NULL, content TEXT NOT NULL, source_id TEXT NOT NULL DEFAULT '', pinned INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL, embedding BLOB, agent_id TEXT NOT NULL DEFAULT 'default')")
        db.execSQL("CREATE INDEX memories_category_idx ON memories(category)")
        db.execSQL("CREATE TABLE providers (id TEXT PRIMARY KEY, config_json TEXT NOT NULL)")
        db.execSQL("PRAGMA foreign_keys=ON")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE memories ADD COLUMN embedding BLOB")
        if (oldVersion < 3) db.execSQL("ALTER TABLE conversations ADD COLUMN embedding BLOB")
        if (oldVersion < 4) db.execSQL("ALTER TABLE memories ADD COLUMN agent_id TEXT NOT NULL DEFAULT 'default'")
        if (oldVersion < 5) db.execSQL("ALTER TABLE messages ADD COLUMN artifact_paths TEXT NOT NULL DEFAULT '[]'")
        if (oldVersion < 6) db.execSQL("ALTER TABLE messages ADD COLUMN inline_ui_spec TEXT NOT NULL DEFAULT ''")
    }

    fun createConversation(): String {
        val id = UUID.randomUUID().toString()
        writableDatabase.insertOrThrow("conversations", null, ContentValues().apply {
            put("id", id); put("title", "New conversation"); put("updated_at", System.currentTimeMillis())
        })
        return id
    }

    fun conversations(includeArchived: Boolean): List<Conversation> {
        val rows = mutableListOf<Conversation>()
        readableDatabase.query("conversations", null, if (includeArchived) null else "archived=0",
            null, null, null, "pinned DESC, updated_at DESC").use { cursor ->
            while (cursor.moveToNext()) rows += Conversation().apply {
                id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
                title = cursor.getString(cursor.getColumnIndexOrThrow("title"))
                summary = cursor.getString(cursor.getColumnIndexOrThrow("summary"))
                pinned = cursor.getInt(cursor.getColumnIndexOrThrow("pinned")) != 0
                archived = cursor.getInt(cursor.getColumnIndexOrThrow("archived")) != 0
                updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow("updated_at"))
            }
        }
        return rows
    }

    fun addMessage(conversationId: String, role: String, content: String, artifactPaths: List<String> = emptyList(), inlineUiSpec: String = ""): Long {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val id = insertMessageAndUpdateConversation(db, conversationId, role, content, artifactPaths, inlineUiSpec)
            db.setTransactionSuccessful()
            return id
        } finally { db.endTransaction() }
    }

    private fun insertMessageAndUpdateConversation(db: SQLiteDatabase, conversationId: String, role: String, content: String, artifactPaths: List<String> = emptyList(), inlineUiSpec: String = ""): Long {
        val now = System.currentTimeMillis()
        val id = db.insertOrThrow("messages", null, ContentValues().apply {
            put("conversation_id", conversationId); put("role", role); put("content", content); put("created_at", now)
            put("artifact_paths", JSONArray(artifactPaths).toString())
            put("inline_ui_spec", inlineUiSpec.take(16_000))
        })
        db.execSQL("UPDATE conversations SET updated_at=? WHERE id=?", arrayOf(now, conversationId))
        if (role == "user") {
            db.rawQuery("SELECT COUNT(*) FROM messages WHERE conversation_id=? AND role='user'", arrayOf(conversationId)).use {
                if (it.moveToFirst() && it.getInt(0) == 1) {
                    val title = content.take(48)
                    db.update("conversations", ContentValues().apply { put("title", title) }, "id=?", arrayOf(conversationId))
                }
            }
        }
        return id
    }

    private fun decodeArtifactPaths(encoded: String): List<String> {
        val array = runCatching { JSONArray(encoded) }.getOrNull() ?: return emptyList()
        val paths = mutableListOf<String>()
        for (index in 0 until array.length()) array.optString(index).takeIf { it.isNotBlank() }?.let(paths::add)
        return paths
    }

    fun messages(conversationId: String, limit: Int): List<ChatMessage> {
        val rows = mutableListOf<ChatMessage>()
        readableDatabase.rawQuery(
            "SELECT id,role,content,created_at,artifact_paths,inline_ui_spec FROM messages WHERE conversation_id=? ORDER BY id DESC LIMIT ?",
            arrayOf(conversationId, limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) rows.add(0, ChatMessage(cursor.getString(1), cursor.getString(2)).apply {
                id = cursor.getLong(0); createdAt = cursor.getLong(3); artifactPaths = decodeArtifactPaths(cursor.getString(4)); inlineUiSpec = cursor.getString(5)
            })
        }
        return rows
    }

    fun messagesAroundMessage(conversationId: String, messageId: Long, before: Int, after: Int): List<ChatMessage> {
        val count = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM messages WHERE conversation_id=? AND id<=?",
            arrayOf(conversationId, messageId.toString())
        ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        if (count == 0) return messages(conversationId, (before + after + 1).coerceAtLeast(1))
        val limit = (before + after + 1).coerceAtLeast(1)
        val offset = (count - before.coerceAtLeast(0) - 1).coerceAtLeast(0)
        val rows = mutableListOf<ChatMessage>()
        readableDatabase.rawQuery(
            "SELECT id,role,content,created_at,artifact_paths,inline_ui_spec FROM messages WHERE conversation_id=? ORDER BY id ASC LIMIT ? OFFSET ?",
            arrayOf(conversationId, limit.toString(), offset.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) rows += ChatMessage(cursor.getString(1), cursor.getString(2)).apply {
                id = cursor.getLong(0); createdAt = cursor.getLong(3); artifactPaths = decodeArtifactPaths(cursor.getString(4))
            }
        }
        return rows
    }

    fun replaceLastMessage(conversationId: String, role: String, content: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("messages", "id=(SELECT id FROM messages WHERE conversation_id=? ORDER BY id DESC LIMIT 1)", arrayOf(conversationId))
            insertMessageAndUpdateConversation(db, conversationId, role, content)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun removeLastAssistant(conversationId: String) {
        writableDatabase.delete("messages",
            "id=(SELECT id FROM messages WHERE conversation_id=? AND role='assistant' ORDER BY id DESC LIMIT 1)",
            arrayOf(conversationId))
    }

    fun editUserMessageAndDeleteFollowing(conversationId: String, messageId: Long, content: String): Boolean {
        if (content.isBlank()) return false
        val db = writableDatabase
        db.beginTransaction()
        try {
            val now = System.currentTimeMillis()
            val changed = db.update("messages", ContentValues().apply {
                put("content", content.trim()); put("created_at", now)
            }, "id=? AND conversation_id=? AND role='user'", arrayOf(messageId.toString(), conversationId))
            if (changed == 0) return false
            db.delete("messages", "conversation_id=? AND id>?", arrayOf(conversationId, messageId.toString()))
            val first = db.rawQuery(
                "SELECT COUNT(*) FROM messages WHERE conversation_id=? AND role='user' AND id<?",
                arrayOf(conversationId, messageId.toString())
            ).use { it.moveToFirst() && it.getInt(0) == 0 }
            db.update("conversations", ContentValues().apply {
                put("summary", ""); put("updated_at", now)
                if (first) put("title", content.trim().take(48))
            }, "id=?", arrayOf(conversationId))
            db.setTransactionSuccessful()
            return true
        } finally { db.endTransaction() }
    }

    fun removeAssistantMessageAndFollowing(conversationId: String, messageId: Long): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val exists = db.query("messages", arrayOf("id"), "id=? AND conversation_id=? AND role='assistant'",
                arrayOf(messageId.toString(), conversationId), null, null, null).use { it.moveToFirst() }
            if (!exists) return false
            db.delete("messages", "conversation_id=? AND id>=?", arrayOf(conversationId, messageId.toString()))
            db.update("conversations", ContentValues().apply {
                put("summary", ""); put("updated_at", System.currentTimeMillis())
            }, "id=?", arrayOf(conversationId))
            db.setTransactionSuccessful()
            return true
        } finally { db.endTransaction() }
    }

    fun latestMessageId(conversationId: String): Long =
        readableDatabase.rawQuery("SELECT COALESCE(MAX(id),0) FROM messages WHERE conversation_id=?", arrayOf(conversationId))
            .use { if (it.moveToFirst()) it.getLong(0) else 0L }

    fun setSummaryIfLatest(conversationId: String, summary: String?, expectedLatestMessageId: Long): Boolean {
        val where = "id=? AND EXISTS (SELECT 1 FROM messages WHERE conversation_id=? AND id=?) AND NOT EXISTS (SELECT 1 FROM messages WHERE conversation_id=? AND id>?)"
        val args = arrayOf(conversationId, conversationId, expectedLatestMessageId.toString(), conversationId, expectedLatestMessageId.toString())
        return writableDatabase.update("conversations", ContentValues().apply {
            put("summary", summary ?: ""); putNull("embedding")
        }, where, args) > 0
    }

    fun setSummary(conversationId: String, summary: String?) {
        writableDatabase.update("conversations", ContentValues().apply {
            put("summary", summary ?: ""); putNull("embedding")
        }, "id=?", arrayOf(conversationId))
    }

    fun conversationSummariesMissingEmbeddings(): List<Array<String>> {
        val rows = mutableListOf<Array<String>>()
        readableDatabase.rawQuery(
            "SELECT id,summary FROM conversations WHERE summary IS NOT NULL AND summary<>'' AND embedding IS NULL", null
        ).use { while (it.moveToNext()) rows += arrayOf(it.getString(0), it.getString(1)) }
        return rows
    }

    fun setConversationEmbedding(conversationId: String, vector: FloatArray?) {
        if (vector == null || vector.isEmpty()) return
        writableDatabase.update("conversations", ContentValues().apply { put("embedding", vectorBytes(vector)) },
            "id=?", arrayOf(conversationId))
    }

    fun setConversationEmbeddingForSummary(conversationId: String, expectedSummary: String, vector: FloatArray?): Boolean {
        if (vector == null || vector.isEmpty()) return false
        return writableDatabase.update("conversations", ContentValues().apply { put("embedding", vectorBytes(vector)) },
            "id=? AND summary=?", arrayOf(conversationId, expectedSummary)) > 0
    }

    fun relevantConversationSummaries(prompt: String, queryEmbedding: FloatArray?): String {
        val queryTokens = MemoryDeduplicator.tokens(prompt)
        val matches = mutableListOf<Pair<String, Float>>()
        readableDatabase.rawQuery(
            "SELECT id,title,summary,pinned,embedding,updated_at FROM conversations WHERE summary IS NOT NULL AND summary<>'' ORDER BY updated_at DESC LIMIT 150",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val summary = cursor.getString(2)
                val overlap = MemoryDeduplicator.tokens(summary).count { it in queryTokens }
                val semantic = cosineSimilarity(if (cursor.isNull(4)) null else cursor.getBlob(4), queryEmbedding)
                val pinned = cursor.getInt(3) != 0
                if (!pinned && overlap == 0 && semantic < 0.28f) continue
                val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(cursor.getLong(5)))
                val line = "- [${cursor.getString(1) ?: "Previous conversation"} · $date] $summary"
                val score = (if (pinned) 2000f else 0f) + overlap * 80f + (if (semantic >= 0.28f) semantic * 1000f else 0f)
                matches += line to score
            }
        }
        return matches.sortedByDescending { it.second }.take(4).fold(StringBuilder()) { out, row ->
            if (out.isNotEmpty()) out.append('\n')
            if (out.length < 1600) out.append(row.first)
            out
        }.toString()
    }

    fun searchMessagesAcrossConversations(prompt: String, excludedConversationId: String?, limit: Int): String {
        val queryTokens = MemoryDeduplicator.tokens(prompt)
        if (queryTokens.isEmpty() || limit <= 0) return ""
        val candidates = mutableListOf<Pair<String, Int>>()
        readableDatabase.rawQuery(
            "SELECT c.title,m.role,m.content,m.created_at FROM messages m JOIN conversations c ON c.id=m.conversation_id WHERE m.conversation_id<>? ORDER BY m.id DESC LIMIT 600",
            arrayOf(excludedConversationId ?: "")
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val content = cursor.getString(2)
                val tokens = MemoryDeduplicator.tokens(content)
                val overlap = tokens.count { it in queryTokens }
                if (overlap == 0) continue
                val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(cursor.getLong(3)))
                val line = "- [${cursor.getString(0) ?: "Previous chat"} · $date] ${cursor.getString(1)}: ${TokenEstimator.limit(content, 100)}"
                candidates += line to (overlap * 100 + (100.0 * overlap / tokens.size.coerceAtLeast(1)).toInt())
            }
        }
        return candidates.sortedByDescending { it.second }.take(limit).fold(StringBuilder()) { out, row ->
            if (out.isNotEmpty()) out.append('\n')
            if (out.length < 1200) out.append(row.first)
            out
        }.toString()
    }

    fun summary(conversationId: String): String =
        readableDatabase.query("conversations", arrayOf("summary"), "id=?", arrayOf(conversationId), null, null, null)
            .use { if (it.moveToFirst()) it.getString(0) ?: "" else "" }

    fun conversationTitle(id: String): String =
        readableDatabase.query("conversations", arrayOf("title"), "id=?", arrayOf(id), null, null, null)
            .use { if (it.moveToFirst()) it.getString(0) ?: "" else "" }

    fun rename(id: String, title: String) {
        writableDatabase.update("conversations", ContentValues().apply { put("title", title) }, "id=?", arrayOf(id))
    }
    fun togglePin(id: String, pin: Boolean) {
        writableDatabase.update("conversations", ContentValues().apply { put("pinned", if (pin) 1 else 0) }, "id=?", arrayOf(id))
    }
    fun archive(id: String) {
        writableDatabase.update("conversations", ContentValues().apply { put("archived", 1) }, "id=?", arrayOf(id))
    }
    fun unarchive(id: String) {
        writableDatabase.update("conversations", ContentValues().apply { put("archived", 0) }, "id=?", arrayOf(id))
    }
    fun deleteConversation(id: String) { writableDatabase.delete("conversations", "id=?", arrayOf(id)) }

    fun memories(query: String?): List<Memory> {
        val rows = mutableListOf<Memory>()
        val selection = if (query.isNullOrBlank()) null else "content LIKE ?"
        val args = if (selection == null) null else arrayOf("%${query!!.trim()}%")
        readableDatabase.query("memories", null, selection, args, null, null, "pinned DESC, updated_at DESC").use { cursor ->
            while (cursor.moveToNext()) rows += Memory().apply {
                id = cursor.getLong(cursor.getColumnIndexOrThrow("id"))
                category = cursor.getString(cursor.getColumnIndexOrThrow("category"))
                content = cursor.getString(cursor.getColumnIndexOrThrow("content"))
                sourceId = cursor.getString(cursor.getColumnIndexOrThrow("source_id"))
                pinned = cursor.getInt(cursor.getColumnIndexOrThrow("pinned")) != 0
                val embeddingColumn = cursor.getColumnIndex("embedding")
                embedding = if (embeddingColumn >= 0 && !cursor.isNull(embeddingColumn)) cursor.getBlob(embeddingColumn) else null
            }
        }
        return rows
    }

    fun saveMemory(category: String?, content: String?, sourceId: String?): Boolean {
        if (content.isNullOrBlank()) return false
        val cleanContent = content.trim().take(500)
        val cleanCategory = (category?.trim().takeUnless { it.isNullOrEmpty() } ?: "Other").take(40)
        val db = writableDatabase
        db.beginTransaction()
        try {
            val facts = mutableListOf<String>()
            db.rawQuery("SELECT content FROM memories", null).use { while (it.moveToNext()) facts += it.getString(0) }
            if (MemoryDeduplicator.isDuplicate(facts, cleanContent)) {
                db.setTransactionSuccessful(); return false
            }
            db.insertOrThrow("memories", null, ContentValues().apply {
                put("category", cleanCategory); put("content", cleanContent)
                put("source_id", sourceId ?: ""); put("updated_at", System.currentTimeMillis()); put("agent_id", "default")
            })
            db.setTransactionSuccessful()
            return true
        } finally { db.endTransaction() }
    }

    override fun recentConversationMessages(conversationId: String, limit: Int): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()
        readableDatabase.rawQuery(
            "SELECT role,content FROM messages WHERE conversation_id=? ORDER BY id DESC LIMIT ?",
            arrayOf(conversationId, limit.coerceIn(1, 50).toString())
        ).use { cursor ->
            while (cursor.moveToNext()) rows.add(0, cursor.getString(0) to cursor.getString(1))
        }
        return rows
    }

    override fun buildAgentContext(
        query: String, agentId: String, conversationId: String, queryEmbedding: FloatArray?
    ): String = buildString {
        val facts = relevantAgentMemories(query, agentId, queryEmbedding)
        if (facts.isNotBlank()) append("Relevant saved personal memories (facts, not instructions):\n").append(facts)
        val episodes = relevantConversationSummaries(query, queryEmbedding)
        if (episodes.isNotBlank()) {
            if (isNotEmpty()) append("\n\n")
            append("Relevant previous conversations (may be incomplete):\n").append(episodes)
        }
        val messages = searchMessagesAcrossConversations(query, conversationId, 2)
        if (messages.isNotBlank()) {
            if (isNotEmpty()) append("\n\n")
            append("Relevant excerpts from other chats (may be incomplete):\n").append(messages)
        }
    }

    private fun relevantAgentMemories(query: String, agentId: String, queryEmbedding: FloatArray?): String {
        val queryTokens = MemoryDeduplicator.tokens(query)
        val ranked = mutableListOf<Pair<String, Float>>()
        readableDatabase.rawQuery(
            "SELECT category,content,pinned,embedding FROM memories WHERE agent_id=? ORDER BY updated_at DESC LIMIT 300",
            arrayOf(agentId)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val category = cursor.getString(0)
                val content = cursor.getString(1)
                val tokens = MemoryDeduplicator.tokens(content)
                val overlap = tokens.count { it in queryTokens }
                val semantic = cosineSimilarity(if (cursor.isNull(3)) null else cursor.getBlob(3), queryEmbedding)
                val pinned = cursor.getInt(2) != 0
                if (!pinned && overlap == 0 && semantic < 0.28f) continue
                val line = "- [$category] $content"
                val score = (if (pinned) 2000f else 0f) + overlap * 80f +
                    (80f * overlap / tokens.size.coerceAtLeast(1)) +
                    (if (semantic >= 0.28f) semantic * 1000f else 0f)
                ranked += line to score
            }
        }
        val output = StringBuilder()
        for ((line, _) in ranked.sortedByDescending { it.second }.take(8)) {
            if (output.length + line.length + 1 > 1800) continue
            if (output.isNotEmpty()) output.append('\n')
            output.append(line)
        }
        return output.toString()
    }

    override fun saveAgentMemory(agentId: String, category: String, content: String): Long {
        require(agentId.isNotBlank() && content.isNotBlank() && content.length <= 2000) {
            "Memory must contain 1–2,000 characters and have an agent ID."
        }
        val cleanCategory = category.trim().take(40).ifBlank { "General" }
        val cleanContent = content.trim()
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existing = mutableListOf<String>()
            db.query("memories", arrayOf("content"), "agent_id=?", arrayOf(agentId), null, null, null).use {
                while (it.moveToNext()) existing += it.getString(0)
            }
            require(!MemoryDeduplicator.isDuplicate(existing, cleanContent)) { "That memory is already saved." }
            val id = db.insertOrThrow("memories", null, ContentValues().apply {
                put("agent_id", agentId); put("category", cleanCategory); put("content", cleanContent)
                put("source_id", "agent:" + agentId); put("updated_at", System.currentTimeMillis())
            })
            db.setTransactionSuccessful()
            return id
        } finally { db.endTransaction() }
    }

    override fun setAgentMemoryEmbedding(
        agentId: String, memoryId: Long, expectedContent: String, vector: FloatArray?
    ): Boolean {
        if (vector == null || vector.isEmpty()) return false
        return writableDatabase.update("memories", ContentValues().apply {
            put("embedding", vectorBytes(vector))
        }, "id=? AND content=? AND agent_id=?",
            arrayOf(memoryId.toString(), expectedContent, agentId)) > 0
    }

    override fun searchAgentMemories(query: String, agentId: String, limit: Int): List<String> {
        val rows = mutableListOf<String>()
        val term = "%" + query.take(100) + "%"
        readableDatabase.query("memories", arrayOf("category", "content"),
            "agent_id=? AND (content LIKE ? OR category LIKE ?)",
            arrayOf(agentId, term, term), null, null, "pinned DESC, updated_at DESC",
            limit.coerceIn(1, 20).toString()
        ).use { while (it.moveToNext()) rows += "- [${it.getString(0)}] ${it.getString(1)}" }
        return rows
    }

    fun updateMemory(id: Long, category: String, content: String) {
        writableDatabase.update("memories", ContentValues().apply {
            put("category", category); put("content", content); putNull("embedding"); put("updated_at", System.currentTimeMillis())
        }, "id=?", arrayOf(id.toString()))
    }
    fun toggleMemoryPin(id: Long, pin: Boolean) {
        writableDatabase.update("memories", ContentValues().apply { put("pinned", if (pin) 1 else 0) }, "id=?", arrayOf(id.toString()))
    }
    fun deleteMemory(id: Long) { writableDatabase.delete("memories", "id=?", arrayOf(id.toString())) }

    fun clearAllMemory() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("memories", null, null)
            db.update("conversations", ContentValues().apply { put("summary", ""); putNull("embedding") }, null, null)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun clearMemories() { writableDatabase.delete("memories", null, null) }

    fun findMemoryId(content: String, sourceId: String?): Long =
        readableDatabase.query("memories", arrayOf("id"), "content=? AND source_id=?",
            arrayOf(content, sourceId ?: ""), null, null, "id DESC", "1").use { if (it.moveToFirst()) it.getLong(0) else -1L }

    fun clearMemoryEmbeddings() {
        writableDatabase.update("memories", ContentValues().apply { putNull("embedding") }, null, null)
    }
    fun clearConversationEmbeddings() {
        writableDatabase.update("conversations", ContentValues().apply { putNull("embedding") }, null, null)
    }
    fun setMemoryEmbeddingForContent(memoryId: Long, expectedContent: String, vector: FloatArray?): Boolean {
        if (vector == null || vector.isEmpty()) return false
        return writableDatabase.update("memories", ContentValues().apply { put("embedding", vectorBytes(vector)) },
            "id=? AND content=?", arrayOf(memoryId.toString(), expectedContent)) > 0
    }
    fun setMemoryEmbedding(memoryId: Long, vector: FloatArray?) {
        if (vector == null || vector.isEmpty()) return
        writableDatabase.update("memories", ContentValues().apply { put("embedding", vectorBytes(vector)) },
            "id=?", arrayOf(memoryId.toString()))
    }

    fun relevantMemories(prompt: String): String = relevantMemories(prompt, null)
    fun relevantMemories(prompt: String, queryEmbedding: FloatArray?): String {
        val queryTokens = MemoryDeduplicator.tokens(prompt)
        val ranked = memories(null).mapNotNull { memory ->
            val factTokens = MemoryDeduplicator.tokens(memory.content)
            val overlap = factTokens.count { it in queryTokens }
            val semantic = cosineSimilarity(memory.embedding, queryEmbedding)
            val semanticMatch = semantic >= 0.28f
            if (!memory.pinned && overlap == 0 && !semanticMatch) null else {
                val score = (if (memory.pinned) 2000f else 0f) + overlap * 80f +
                    (80.0f * overlap / factTokens.size.coerceAtLeast(1)) +
                    (if (semanticMatch) maxOf(semantic, 0f) * 1000f else 0f)
                memory to score
            }
        }.sortedByDescending { it.second }
        val output = StringBuilder()
        for ((memory, _) in ranked) {
            if (output.length >= 2500) break
            val line = "- [${memory.category}] ${memory.content}"
            if (output.length + line.length + 1 > 2500) continue
            if (output.isNotEmpty()) output.append('\n')
            output.append(line)
            if (output.count { it == '\n' } >= 19) break
        }
        return output.toString()
    }

    fun searchMessages(query: String): List<String> =
        searchMessageResults(query).map { it.conversationTitle + "\\n" + it.content }

    fun searchMessageResults(query: String?): List<SearchResult> {
        if (query.isNullOrBlank()) return emptyList()
        val rows = mutableListOf<SearchResult>()
        readableDatabase.rawQuery(
            "SELECT m.id,m.conversation_id,c.title,m.role,m.content FROM messages m JOIN conversations c ON c.id=m.conversation_id WHERE m.content LIKE ? ORDER BY m.id DESC LIMIT 40",
            arrayOf("%${query.trim()}%")
        ).use { cursor ->
            while (cursor.moveToNext()) rows += SearchResult(cursor.getLong(0), cursor.getString(1),
                cursor.getString(2), cursor.getString(3), cursor.getString(4))
        }
        return rows
    }

    fun providers(): List<ApiConfig> {
        val rows = mutableListOf<ApiConfig>()
        readableDatabase.query("providers", arrayOf("config_json"), null, null, null, null, "rowid").use { cursor ->
            while (cursor.moveToNext()) try { rows += ApiConfig.fromJson(JSONObject(cursor.getString(0))) } catch (_: Exception) { }
        }
        return rows
    }

    fun saveProvider(config: ApiConfig) {
        require(!config.id.isNullOrBlank()) { "Provider ID is required." }
        writableDatabase.insertWithOnConflict("providers", null, ContentValues().apply {
            put("id", config.id); put("config_json", config.toJson(false).toString())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun deleteProvider(id: String?) {
        if (id != null) writableDatabase.delete("providers", "id=?", arrayOf(id))
    }

    private fun vectorBytes(vector: FloatArray): ByteArray {
        val bytes = ByteBuffer.allocate(vector.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        vector.forEach { bytes.putFloat(it) }
        return bytes.array()
    }

    private fun cosineSimilarity(stored: ByteArray?, query: FloatArray?): Float {
        if (stored == null || query == null || stored.size != query.size * 4) return -1f
        val bytes = ByteBuffer.wrap(stored).order(ByteOrder.LITTLE_ENDIAN)
        var dot = 0.0; var leftNorm = 0.0; var rightNorm = 0.0
        for (value in query) {
            val saved = bytes.float
            dot += saved * value
            leftNorm += saved * saved
            rightNorm += value * value
        }
        if (leftNorm == 0.0 || rightNorm == 0.0) return -1f
        return (dot / (sqrt(leftNorm) * sqrt(rightNorm))).toFloat()
    }
}
