package com.personalai.app.memory;

import android.content.Context;

import androidx.work.BackoffPolicy;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import com.personalai.app.ApiConfig;
import com.personalai.app.AppDb;
import com.personalai.app.LocalEmbeddingEngine;
import com.personalai.app.MemoryExtractionWorker;
import com.personalai.app.data.preferences.AppPreferences;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Coordinates durable memory work independently of Activities and screen views.
 * SQLite remains the source of truth; semantic vectors are optional accelerators.
 */
public final class MemoryManager {
    public interface ModelListener {
        void onProgress(int percent);
        void onInstalled();
        void onIndexed(int count);
        void onError(String message);
    }

    public interface IndexListener {
        void onIndexed(int count);
    }

    private final Context appContext;
    private final AppDb database;
    private final LocalEmbeddingEngine embeddings;
    private final AppPreferences preferences;
    private final WorkManager workManager;

    public MemoryManager(Context context, AppDb database, LocalEmbeddingEngine embeddings) {
        this.appContext = context.getApplicationContext();
        this.database = database;
        this.embeddings = embeddings;
        this.preferences = new AppPreferences(appContext);
        this.workManager = WorkManager.getInstance(appContext);
    }

    public boolean isModelInstalled() {
        return embeddings.isInstalled();
    }

    public boolean isSemanticRetrievalEnabled() {
        return preferences.getBoolean("semantic_memory", false);
    }

    public boolean isAutomaticSaveEnabled() {
        return preferences.getBoolean("auto_memory", true);
    }

    public void setRecallEnabled(boolean enabled) {
        preferences.putBoolean("memory_enabled", enabled);
    }

    public void setAutomaticSaveEnabled(boolean enabled) {
        preferences.putBoolean("auto_memory", enabled);
    }

    public void setSemanticRetrievalEnabled(boolean enabled) {
        preferences.putBoolean("semantic_memory", enabled);
    }

    public void clearAll() {
        workManager.cancelAllWorkByTag("memory-extraction");
        preferences.putString("memory_status", "idle");
        database.clearAllMemory();
    }

    public void removeModel() {
        preferences.putBoolean("semantic_memory", false);
        embeddings.uninstall();
        database.clearMemoryEmbeddings();
        database.clearConversationEmbeddings();
    }

    public void scheduleExtraction(ApiConfig config, String conversationId) {
        if (!isAutomaticSaveEnabled() || config == null || config.id == null
                || conversationId == null || conversationId.trim().isEmpty()) return;
        Data input = new Data.Builder()
                .putString("conversation_id", conversationId)
                .putString("provider_id", config.id)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(MemoryExtractionWorker.class)
                .setInputData(input)
                .addTag("memory-extraction")
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        preferences.putString("memory_status", "queued");
        workManager.enqueueUniqueWork("memory-extraction-" + conversationId,
                ExistingWorkPolicy.REPLACE, request);
    }

    public void refreshWorkStatus(Executor callbackExecutor, Consumer<String> callback) {
        try {
            com.google.common.util.concurrent.ListenableFuture<List<WorkInfo>> future =
                    workManager.getWorkInfosByTag("memory-extraction");
            future.addListener(() -> {
                try {
                    List<WorkInfo> work = future.get();
                    boolean active = false;
                    for (WorkInfo info : work) {
                        WorkInfo.State state = info.getState();
                        if (state == WorkInfo.State.RUNNING || state == WorkInfo.State.ENQUEUED
                                || state == WorkInfo.State.BLOCKED) {
                            active = true;
                            break;
                        }
                    }
                    String savedStatus = preferences.getString("memory_status", "idle");
                    String message = active ? "Memory extraction is running in the background."
                            : ("failed".equals(savedStatus)
                            ? "A memory update failed after retries. It will retry after a future chat."
                            : ("success".equals(savedStatus)
                            ? "Memory updated successfully · stored on this device."
                            : "Your personal context is stored on this device."));
                    callback.accept(message);
                } catch (Exception ignored) {
                    // A transient WorkManager read failure must not interrupt memory retrieval.
                }
            }, callbackExecutor);
        } catch (Exception ignored) {
            // Keep the existing status text when WorkManager is temporarily unavailable.
        }
    }

    public void downloadAndIndex(Executor executor, ModelListener listener) {
        try {
            executor.execute(() -> {
                try {
                    embeddings.download(listener::onProgress);
                    preferences.putBoolean("semantic_memory", true);
                    listener.onInstalled();
                    listener.onIndexed(indexExistingMemories());
                } catch (Exception error) {
                    listener.onError(error.getMessage() == null
                            ? "Could not install the local model." : error.getMessage());
                }
            });
        } catch (RejectedExecutionException error) {
            listener.onError("Could not start model download.");
        }
    }

    public void indexExistingAsync(Executor executor, IndexListener listener) {
        try {
            executor.execute(() -> listener.onIndexed(indexExistingMemories()));
        } catch (RejectedExecutionException ignored) {
            // The app is shutting down; keyword retrieval remains available.
        }
    }

    public void queueEmbedding(Executor executor, long memoryId, String content) {
        if (memoryId <= 0 || content == null || content.trim().isEmpty()
                || !embeddings.isInstalled() || !isSemanticRetrievalEnabled()) return;
        try {
            executor.execute(() -> {
                try {
                    float[] vector = embeddings.embed(content);
                    if (isSemanticRetrievalEnabled() && embeddings.isInstalled()) {
                        database.setMemoryEmbeddingForContent(memoryId, content, vector);
                    }
                } catch (Exception ignored) {
                    // Keep the saved memory searchable through keyword retrieval.
                }
            });
        } catch (RejectedExecutionException ignored) {
            // The save itself is durable; it can be indexed during the next rebuild.
        }
    }

    private int indexExistingMemories() {
        int indexed = 0;
        if (!embeddings.isInstalled() || !isSemanticRetrievalEnabled()) return 0;
        for (AppDb.Memory memory : database.memories(null)) {
            if (memory.embedding != null) continue;
            if (!isSemanticRetrievalEnabled() || !embeddings.isInstalled()) break;
            try {
                float[] vector = embeddings.embed(memory.content);
                if (isSemanticRetrievalEnabled() && embeddings.isInstalled()
                        && database.setMemoryEmbeddingForContent(memory.id, memory.content, vector)) {
                    indexed++;
                }
            } catch (Exception ignored) {
                // Keep the fact available to keyword retrieval.
            }
        }
        for (String[] episode : database.conversationSummariesMissingEmbeddings()) {
            if (!isSemanticRetrievalEnabled() || !embeddings.isInstalled()) break;
            try {
                float[] vector = embeddings.embed(episode[1]);
                if (isSemanticRetrievalEnabled() && embeddings.isInstalled()
                        && database.setConversationEmbeddingForSummary(episode[0], episode[1], vector)) {
                    indexed++;
                }
            } catch (Exception ignored) {
                // Episodic summaries remain available to keyword retrieval.
            }
        }
        return indexed;
    }
}
