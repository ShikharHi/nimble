package com.personalai.app.memory

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.personalai.app.ApiConfig
import com.personalai.app.AppDb
import com.personalai.app.LocalEmbeddingEngine
import com.personalai.app.MemoryExtractionWorker
import com.personalai.app.data.preferences.AppPreferences
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.function.Consumer

/** Coordinates durable on-device memory extraction and optional local semantic vectors. */
class MemoryManager(context: Context, private val database: AppDb, private val embeddings: LocalEmbeddingEngine) {
    interface ModelListener {
        fun onProgress(percent: Int)
        fun onInstalled()
        fun onIndexed(count: Int)
        fun onError(message: String)
    }
    fun interface IndexListener { fun onIndexed(count: Int) }

    private val appContext = context.applicationContext
    private val preferences = AppPreferences(appContext)
    private val workManager = WorkManager.getInstance(appContext)

    fun isModelInstalled(): Boolean = embeddings.isInstalled()
    fun isSemanticRetrievalEnabled(): Boolean = preferences.getBoolean("semantic_memory", false)
    fun isAutomaticSaveEnabled(): Boolean = preferences.getBoolean("auto_memory", true)
    fun setRecallEnabled(enabled: Boolean) = preferences.putBoolean("memory_enabled", enabled)
    fun setAutomaticSaveEnabled(enabled: Boolean) = preferences.putBoolean("auto_memory", enabled)
    fun setSemanticRetrievalEnabled(enabled: Boolean) = preferences.putBoolean("semantic_memory", enabled)

    fun clearAll() {
        workManager.cancelAllWorkByTag("memory-extraction")
        preferences.putString("memory_status", "idle")
        database.clearAllMemory()
    }
    fun removeModel() {
        preferences.putBoolean("semantic_memory", false)
        embeddings.uninstall()
        database.clearMemoryEmbeddings()
        database.clearConversationEmbeddings()
    }

    fun scheduleExtraction(config: ApiConfig?, conversationId: String?) {
        val providerId = config?.id
        if (!isAutomaticSaveEnabled() || providerId.isNullOrBlank() || conversationId.isNullOrBlank()) return
        val input = Data.Builder().putString("conversation_id", conversationId)
            .putString("provider_id", providerId).build()
        val request = OneTimeWorkRequest.Builder(MemoryExtractionWorker::class.java)
            .setInputData(input).addTag("memory-extraction")
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build()
        preferences.putString("memory_status", "queued")
        workManager.enqueueUniqueWork("memory-extraction-$conversationId", ExistingWorkPolicy.REPLACE, request)
    }

    fun refreshWorkStatus(callbackExecutor: Executor, callback: Consumer<String>) {
        try {
            val future: ListenableFuture<List<WorkInfo>> = workManager.getWorkInfosByTag("memory-extraction")
            future.addListener({
                try {
                    val active = future.get().any { it.state == WorkInfo.State.RUNNING ||
                        it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED }
                    val saved = preferences.getString("memory_status", "idle")
                    val message = when {
                        active -> "Memory extraction is running in the background."
                        saved == "failed" -> "A memory update failed after retries. It will retry after a future chat."
                        saved == "success" -> "Memory updated successfully · stored on this device."
                        else -> "Your personal context is stored on this device."
                    }
                    callback.accept(message)
                } catch (_: Exception) { }
            }, callbackExecutor)
        } catch (_: Exception) { }
    }

    fun downloadAndIndex(executor: Executor, listener: ModelListener) {
        try {
            executor.execute {
                try {
                    embeddings.download(listener::onProgress)
                    preferences.putBoolean("semantic_memory", true)
                    listener.onInstalled()
                    listener.onIndexed(indexExistingMemories())
                } catch (error: Exception) {
                    listener.onError(error.message ?: "Could not install the local model.")
                }
            }
        } catch (_: RejectedExecutionException) {
            listener.onError("Could not start model download.")
        }
    }

    fun indexExistingAsync(executor: Executor, listener: IndexListener) {
        try { executor.execute { listener.onIndexed(indexExistingMemories()) } }
        catch (_: RejectedExecutionException) { }
    }

    fun queueEmbedding(executor: Executor, memoryId: Long, content: String?) {
        if (memoryId <= 0 || content.isNullOrBlank() || !embeddings.isInstalled() || !isSemanticRetrievalEnabled()) return
        try {
            executor.execute {
                try {
                    val vector = embeddings.embed(content)
                    if (isSemanticRetrievalEnabled() && embeddings.isInstalled())
                        database.setMemoryEmbeddingForContent(memoryId, content, vector)
                } catch (_: Exception) { }
            }
        } catch (_: RejectedExecutionException) { }
    }

    private fun indexExistingMemories(): Int {
        if (!embeddings.isInstalled() || !isSemanticRetrievalEnabled()) return 0
        var indexed = 0
        for (memory in database.memories(null)) {
            if (!isSemanticRetrievalEnabled() || !embeddings.isInstalled()) break
            if (memory.embedding != null) continue
            try {
                val vector = embeddings.embed(memory.content)
                if (isSemanticRetrievalEnabled() && embeddings.isInstalled() &&
                    database.setMemoryEmbeddingForContent(memory.id, memory.content, vector)) indexed++
            } catch (_: Exception) { }
        }
        for (episode in database.conversationSummariesMissingEmbeddings()) {
            if (!isSemanticRetrievalEnabled() || !embeddings.isInstalled()) break
            try {
                val vector = embeddings.embed(episode[1])
                if (isSemanticRetrievalEnabled() && embeddings.isInstalled() &&
                    database.setConversationEmbeddingForSummary(episode[0], episode[1], vector)) indexed++
            } catch (_: Exception) { }
        }
        return indexed
    }
}
