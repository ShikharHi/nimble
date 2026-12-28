package com.personalai.app

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.personalai.app.data.preferences.AppPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Durable, retryable extraction of user-stated facts and conversation summaries. */
class MemoryExtractionWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    private fun setStatus(status: String) {
        AppPreferences(applicationContext).putString("memory_status", status)
    }

    override fun doWork(): Result {
        val context = applicationContext
        val conversationId = inputData.getString("conversation_id")
        val providerId = inputData.getString("provider_id")
        if (conversationId.isNullOrBlank() || providerId.isNullOrBlank()) {
            setStatus("failed"); return Result.failure()
        }

        val database = AppDb(context)
        val embeddings = LocalEmbeddingEngine(context)
        try {
            val preferences = AppPreferences(context)
            if (!preferences.shared().getBoolean("auto_memory", true)) {
                setStatus("disabled"); return Result.success()
            }
            val config = database.providers().firstOrNull { it.id == providerId }
                ?: run { setStatus("failed"); return Result.failure() }
            config.token = SecretStore(context).get("token_$providerId")
            if (config.token.isNullOrBlank()) {
                setStatus("failed"); return Result.failure()
            }

            val transcript = database.messages(conversationId, 32)
            if (transcript.size < 2) { setStatus("success"); return Result.success() }
            val sourceMessageId = database.latestMessageId(conversationId)
            val conversation = transcript.joinToString("\n") { "${it.role}: ${it.content}" }
            val request = JSONArray()
                .put(JSONObject().put("role", "system").put("content",
                    "Extract only durable facts the user explicitly stated about themselves. Never infer sensitive personal attributes, diagnoses, beliefs, or secrets. Do not store temporary requests, guesses, or assistant claims. Return only valid JSON with keys summary and memories. summary must capture the main topic, important user-stated facts, decisions, projects, and outstanding tasks that may help in future conversations (max 1200 characters). memories must be an array of at most 8 objects with category and content; each content must be one concise, independently useful fact (max 300 characters). Use an empty array when there are no durable facts. Categories: Personal, Preferences, Projects, Goals, Work, Education, Other."))
                .put(JSONObject().put("role", "user").put("content", conversation))

            val response = OpenAiClient().complete(config, request)
            if (isStopped) return Result.success()
            val start = response.indexOf('{')
            val end = response.lastIndexOf('}')
            require(start >= 0 && end > start) { "Invalid memory response." }
            val extracted = JSONObject(response.substring(start, end + 1))
            if (database.latestMessageId(conversationId) != sourceMessageId) return Result.success()

            val summary = extracted.optString("summary", "").trim().take(1200)
            val semanticEnabled = preferences.shared().getBoolean("semantic_memory", false)
            val summarySaved = summary.isNotEmpty() && !isStopped &&
                database.setSummaryIfLatest(conversationId, summary, sourceMessageId)
            if (summarySaved && semanticEnabled && embeddings.isInstalled() && !isStopped) {
                try {
                    val vector = embeddings.embed(summary)
                    if (embeddings.isInstalled() && preferences.shared().getBoolean("semantic_memory", false))
                        database.setConversationEmbeddingForSummary(conversationId, summary, vector)
                } catch (_: Exception) { }
            }

            val facts = extracted.optJSONArray("memories")
            if (facts != null) {
                for (index in 0 until minOf(facts.length(), 8)) {
                    val fact = facts.optJSONObject(index) ?: continue
                    if (isStopped || database.latestMessageId(conversationId) != sourceMessageId) return Result.success()
                    val text = fact.optString("content", "").trim().take(300).trim()
                    if (text.isEmpty()) continue
                    var category = fact.optString("category", "Other").trim()
                    if (!category.matches(Regex("(?i)Personal|Preferences|Projects|Goals|Work|Education|Other"))) category = "Other"
                    if (database.saveMemory(category, text, conversationId) && semanticEnabled && embeddings.isInstalled()) {
                        try {
                            val memoryId = database.findMemoryId(text, conversationId)
                            val vector = embeddings.embed(text)
                            if (memoryId > 0 && embeddings.isInstalled() &&
                                preferences.shared().getBoolean("semantic_memory", false))
                                database.setMemoryEmbeddingForContent(memoryId, text, vector)
                        } catch (_: Exception) { }
                    }
                }
            }
            setStatus("success")
            return Result.success()
        } catch (_: Exception) {
            return if (runAttemptCount < 8) {
                setStatus("retrying"); Result.retry()
            } else {
                setStatus("failed"); Result.failure()
            }
        } finally {
            embeddings.close()
            database.close()
        }
    }
}
