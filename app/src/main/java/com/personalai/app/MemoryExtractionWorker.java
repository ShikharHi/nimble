package com.personalai.app;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** Durable, retryable extraction of episodic summaries and long-term memory facts. */
public final class MemoryExtractionWorker extends Worker {
    public MemoryExtractionWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    private void setStatus(String status) {
        getApplicationContext().getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
                .edit().putString("memory_status", status).apply();
    }

    @NonNull @Override public Result doWork() {
        Context context = getApplicationContext();
        String conversationId = getInputData().getString("conversation_id");
        String providerId = getInputData().getString("provider_id");
        if (conversationId == null || providerId == null) { setStatus("failed"); return Result.failure(); }

        AppDb db = new AppDb(context);
        LocalEmbeddingEngine embeddings = new LocalEmbeddingEngine(context);
        try {
            if (!context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
                    .getBoolean("auto_memory", true)) { setStatus("disabled"); return Result.success(); }

            ApiConfig config = null;
            for (ApiConfig item : db.providers()) {
                if (providerId.equals(item.id)) { config = item; break; }
            }
            if (config == null) { setStatus("failed"); return Result.failure(); }
            config.token = new SecretStore(context).get("token_" + config.id);
            if (config.token == null || config.token.trim().isEmpty()) { setStatus("failed"); return Result.failure(); }

            List<ChatMessage> transcript = db.messages(conversationId, 32);
            if (transcript.size() < 2) { setStatus("success"); return Result.success(); }
            long sourceMessageId = db.latestMessageId(conversationId);

            StringBuilder conversation = new StringBuilder();
            for (ChatMessage item : transcript) {
                conversation.append(item.role).append(": ").append(item.content).append('\n');
            }
            JSONArray request = new JSONArray();
            request.put(new JSONObject().put("role", "system").put("content",
                    "Extract only durable facts the user explicitly stated about themselves. Never infer sensitive " +
                    "personal attributes, diagnoses, beliefs, or secrets. Do not store temporary requests, guesses, " +
                    "or assistant claims. Return only valid JSON with keys summary and memories. " +
                    "summary must capture the main topic, important user-stated facts, decisions, projects, and outstanding tasks " +
                    "that may help in future conversations (max 1200 characters). " +
                    "memories must be an array of at most 8 objects with category and content; each content " +
                    "must be one concise, independently useful fact (max 300 characters). Use an empty array " +
                    "when there are no durable facts. Categories: Personal, Preferences, Projects, Goals, Work, Education, Other."));
            request.put(new JSONObject().put("role", "user").put("content", conversation.toString()));

            String response = new OpenAiClient().complete(config, request);
            if (isStopped()) return Result.success();
            int jsonStart = response.indexOf('{'), jsonEnd = response.lastIndexOf('}');
            if (jsonStart < 0 || jsonEnd <= jsonStart) throw new IllegalArgumentException("Invalid memory response.");
            JSONObject extracted = new JSONObject(response.substring(jsonStart, jsonEnd + 1));

            // A newer user turn wins. Never let a slower extraction overwrite fresher context.
            if (db.latestMessageId(conversationId) != sourceMessageId) return Result.success();

            String summary = extracted.optString("summary", "").trim();
            if (summary.length() > 1200) summary = summary.substring(0, 1200);
            boolean semanticEnabled = context.getSharedPreferences(
                    "MainActivity", Context.MODE_PRIVATE).getBoolean("semantic_memory", false);
            boolean summarySaved = !summary.isEmpty() && !isStopped()
                    && db.setSummaryIfLatest(conversationId, summary, sourceMessageId);
            if (summarySaved && semanticEnabled && embeddings.isInstalled() && !summary.isEmpty()
                    && context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
                    .getBoolean("semantic_memory", false)) {
                try {
                    float[] vector = embeddings.embed(summary);
                    if (embeddings.isInstalled() && context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
                            .getBoolean("semantic_memory", false)) {
                        db.setConversationEmbeddingForSummary(conversationId, summary, vector);
                    }
                } catch (Exception ignored) { /* Summary remains available for keyword retrieval. */ }
            }
            JSONArray facts = extracted.optJSONArray("memories");
            if (facts != null) {
                for (int i = 0; i < Math.min(facts.length(), 8); i++) {
                    JSONObject fact = facts.optJSONObject(i);
                    if (fact == null) continue;
                    if (isStopped() || db.latestMessageId(conversationId) != sourceMessageId) return Result.success();
                    String content = fact.optString("content", "").trim();
                    if (content.isEmpty()) continue;
                    if (content.length() > 300) content = content.substring(0, 300).trim();
                    String category = fact.optString("category", "Other").trim();
                    if (!category.matches("(?i)Personal|Preferences|Projects|Goals|Work|Education|Other")) category = "Other";
                    if (db.saveMemory(category, content, conversationId) && semanticEnabled && embeddings.isInstalled()) {
                        try {
                            long memoryId = db.findMemoryId(content, conversationId);
                            float[] vector = embeddings.embed(content);
                            if (memoryId > 0 && embeddings.isInstalled()
                                    && context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
                                    .getBoolean("semantic_memory", false)) {
                                db.setMemoryEmbeddingForContent(memoryId, content, vector);
                            }
                        } catch (Exception ignored) {
                            // Saved fact remains searchable with keyword retrieval.
                        }
                    }
                }
            }
            setStatus("success");
            return Result.success();
        } catch (Exception error) {
            if (getRunAttemptCount() < 8) {
                setStatus("retrying");
                return Result.retry();
            }
            setStatus("failed");
            return Result.failure();
        } finally {
            embeddings.close();
            db.close();
        }
    }
}
