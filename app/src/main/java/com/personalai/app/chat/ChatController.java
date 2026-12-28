package com.personalai.app.chat;

import com.personalai.app.ApiConfig;
import com.personalai.app.AppDb;
import com.personalai.app.ChatMessage;
import com.personalai.app.ContextBuilder;
import com.personalai.app.LocalEmbeddingEngine;
import com.personalai.app.OpenAiClient;
import com.personalai.app.data.preferences.AppPreferences;

import org.json.JSONArray;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * Owns chat request preparation, memory context assembly, streaming, cancellation,
 * and persistence of generated assistant turns. Activities provide presentation callbacks.
 */
public final class ChatController implements AutoCloseable {
    public interface Listener {
        boolean isConversationVisible(String conversationId);
        void onStateChanged(boolean preparing, boolean generating);
        void onStatus(String status);
        void onToast(String message);
        void onSemanticMemorySuggestion(String lastUserMessage);
        void onAssistantStarted();
        void onAssistantText(String fullText);
        void onAssistantCompleted(String content, long messageId);
        void onAssistantEmpty();
        void onAssistantFailed(String partialContent, long messageId, String error);
        void onScrollToBottom();
        void onQueueMemoryExtraction(ApiConfig config, String conversationId);
        void onTitleRefresh();
    }

    private final AppDb database;
    private final OpenAiClient api;
    private final LocalEmbeddingEngine embeddings;
    private final AppPreferences preferences;
    private final Executor backgroundExecutor;
    private final Executor mainExecutor;
    private final Listener listener;

    private boolean preparing;
    private boolean generating;
    private boolean closed;
    private String generationConversationId;
    private String preparingConversationId;
    private long preparationToken;
    private long generationToken;
    private final StringBuilder draft = new StringBuilder();

    public ChatController(AppDb database, OpenAiClient api, LocalEmbeddingEngine embeddings,
                          AppPreferences preferences, Executor backgroundExecutor,
                          Executor mainExecutor, Listener listener) {
        this.database = database;
        this.api = api;
        this.embeddings = embeddings;
        this.preferences = preferences;
        this.backgroundExecutor = backgroundExecutor;
        this.mainExecutor = mainExecutor;
        this.listener = listener;
    }

    public boolean isPreparing() { return preparing; }
    public boolean isGenerating() { return generating; }
    public boolean isPreparingForConversation(String conversationId) {
        return preparing && preparingConversationId != null
                && preparingConversationId.equals(conversationId);
    }
    public boolean isPreparingForOtherConversation(String conversationId) {
        return preparing && preparingConversationId != null
                && !preparingConversationId.equals(conversationId);
    }
    public boolean isGeneratingForConversation(String conversationId) {
        return generating && generationConversationId != null
                && generationConversationId.equals(conversationId);
    }
    public String currentDraftText() { return draft.toString(); }
    public String generationConversationId() { return generationConversationId; }

    public boolean isGeneratingForOtherConversation(String conversationId) {
        return generating && generationConversationId != null
                && !generationConversationId.equals(conversationId);
    }

    public void generate(ApiConfig config, String targetConversation) {
        if (closed || preparing || generating) return;
        if (config == null || config.token == null || config.token.trim().isEmpty()) {
            listener.onToast("Add an API token in provider settings.");
            return;
        }
        if (targetConversation == null || targetConversation.trim().isEmpty()) {
            listener.onToast("There is no conversation to send.");
            return;
        }

        final List<ChatMessage> history = database.messages(targetConversation, 80);
        if (history.isEmpty() || !"user".equals(history.get(history.size() - 1).role)) {
            listener.onToast("There is no user message to send.");
            return;
        }
        final String lastUserText = history.get(history.size() - 1).content;
        suggestSemanticMemoryIfUseful(lastUserText);

        final boolean memoryEnabled = preferences.getBoolean("memory_enabled", true);
        final boolean semanticEnabled = preferences.getBoolean("semantic_memory", false);
        preparing = true;
        preparingConversationId = targetConversation;
        final long preparationRequestToken = ++preparationToken;
        listener.onStateChanged(preparing, generating);
        listener.onStatus("Preparing your context…");

        try {
            backgroundExecutor.execute(() -> {
                JSONArray messages = null;
                Exception preparationError = null;
                try {
                    float[] queryEmbedding = null;
                    if (memoryEnabled && semanticEnabled && embeddings.isInstalled()) {
                        try {
                            queryEmbedding = embeddings.embed(lastUserText);
                        } catch (Exception ignored) {
                            // Keyword and episodic search remain available.
                        }
                    }
                    String relevant = memoryEnabled
                            ? database.relevantMemories(lastUserText, queryEmbedding) : "";
                    String episodic = "";
                    if (memoryEnabled) {
                        episodic = database.relevantConversationSummaries(lastUserText, queryEmbedding);
                        String pastMessages = database.searchMessagesAcrossConversations(
                                lastUserText, targetConversation, 3);
                        if (!pastMessages.isEmpty()) {
                            episodic += (episodic.isEmpty() ? "" : "\n") + pastMessages;
                        }
                    }
                    String summary = memoryEnabled ? database.summary(targetConversation) : "";
                    messages = ContextBuilder.build(config, relevant, episodic, summary, history);
                } catch (Exception error) {
                    preparationError = error;
                }

                final JSONArray preparedMessages = messages;
                final Exception error = preparationError;
                mainExecutor.execute(() -> {
                    if (closed || preparationRequestToken != preparationToken) return;
                    preparing = false;
                    preparingConversationId = null;
                    listener.onStateChanged(preparing, generating);
                    if (error != null) {
                        if (listener.isConversationVisible(targetConversation)) {
                            listener.onStatus("Could not prepare context");
                        }
                        listener.onToast("Could not prepare the request: " + error.getMessage());
                        return;
                    }
                    // Continue the submitted turn even when the user navigates to another chat.
                    beginGeneration(config, targetConversation, preparedMessages);
                });
            });
        } catch (RejectedExecutionException error) {
            preparationToken++;
            preparing = false;
            preparingConversationId = null;
            listener.onStateChanged(preparing, generating);
            listener.onToast("Could not prepare the request.");
        }
    }

    public void stop() {
        if (preparing) {
            String target = preparingConversationId;
            preparationToken++;
            preparing = false;
            preparingConversationId = null;
            listener.onStateChanged(preparing, generating);
            if (listener.isConversationVisible(target)) {
                listener.onStatus("Preparation stopped");
            }
        }
        if (!generating) return;
        String target = generationConversationId;
        api.cancel();
        generationToken++;
        if (draft.length() > 0 && target != null) {
            database.addMessage(target, "assistant", draft.toString());
        }
        generating = false;
        generationConversationId = null;
        draft.setLength(0);
        listener.onStateChanged(preparing, generating);
        if (listener.isConversationVisible(target)) {
            listener.onStatus("Generation stopped");
        }
    }

    public void cancelForConversation(String targetConversation) {
        if (targetConversation == null) return;
        boolean cancelled = false;
        if (preparing && targetConversation.equals(preparingConversationId)) {
            preparationToken++;
            preparing = false;
            preparingConversationId = null;
            cancelled = true;
        }
        if (generating && targetConversation.equals(generationConversationId)) {
            api.cancel();
            generationToken++;
            generating = false;
            generationConversationId = null;
            draft.setLength(0);
            cancelled = true;
        }
        if (cancelled) listener.onStateChanged(preparing, generating);
    }

    private void beginGeneration(ApiConfig config, String targetConversation, JSONArray messages) {
        if (closed || generating) return;
        final long requestToken = ++generationToken;
        final StringBuilder responseDraft = new StringBuilder();
        generationConversationId = targetConversation;
        generating = true;
        draft.setLength(0);
        listener.onStateChanged(preparing, generating);
        if (listener.isConversationVisible(targetConversation)) {
            listener.onStatus("Thinking · " + config.model);
            listener.onAssistantStarted();
            listener.onScrollToBottom();
        }

        try {
            api.stream(config, messages, new OpenAiClient.Listener() {
                @Override public void onText(String text) {
                    if (closed || requestToken != generationToken) return;
                    responseDraft.append(text);
                    draft.setLength(0);
                    draft.append(responseDraft);
                    if (listener.isConversationVisible(targetConversation)) {
                        listener.onAssistantText(responseDraft.toString());
                        listener.onScrollToBottom();
                    }
                }

                @Override public void onComplete() {
                    if (closed || requestToken != generationToken) return;
                    String content = responseDraft.toString();
                    if (!content.isEmpty()) {
                        long id = database.addMessage(targetConversation, "assistant", content);
                        if (listener.isConversationVisible(targetConversation)) {
                            listener.onAssistantCompleted(content, id);
                            listener.onStatus("");
                        }
                        listener.onTitleRefresh();
                        listener.onQueueMemoryExtraction(config, targetConversation);
                    } else if (listener.isConversationVisible(targetConversation)) {
                        listener.onAssistantEmpty();
                        listener.onStatus("No response received");
                    }
                    generating = false;
                    generationConversationId = null;
                    draft.setLength(0);
                    listener.onStateChanged(preparing, generating);
                }

                @Override public void onError(String message) {
                    if (closed || requestToken != generationToken) return;
                    String content = responseDraft.toString();
                    long id = content.isEmpty() ? -1L
                            : database.addMessage(targetConversation, "assistant", content);
                    if (listener.isConversationVisible(targetConversation)) {
                        listener.onAssistantFailed(content, id, message);
                        listener.onStatus("Request failed · tap the message for options");
                    } else {
                        listener.onToast("Request failed: " + message);
                    }
                    generating = false;
                    generationConversationId = null;
                    draft.setLength(0);
                    listener.onStateChanged(preparing, generating);
                }
            });
        } catch (RuntimeException error) {
            String message = error.getMessage() == null
                    ? "Could not start the provider request." : error.getMessage();
            if (listener.isConversationVisible(targetConversation)) {
                listener.onAssistantFailed("", -1L, message);
                listener.onStatus("Request could not be started");
            }
            listener.onToast(message);
            generating = false;
            generationConversationId = null;
            draft.setLength(0);
            listener.onStateChanged(preparing, generating);
        }
    }

    private void suggestSemanticMemoryIfUseful(String message) {
        if (embeddings.isInstalled()
                || preferences.getBoolean("semantic_memory", false)
                || preferences.getBoolean("semantic_prompt_dismissed", false)
                || !looksLikeMemoryRecall(message)) return;
        listener.onSemanticMemorySuggestion(message);
    }

    private boolean looksLikeMemoryRecall(String message) {
        String value = message == null ? "" : message.toLowerCase(Locale.ROOT);
        return value.contains("last week") || value.contains("previous chat")
                || value.contains("earlier conversation") || value.contains("what did i tell")
                || value.contains("what did i say") || value.contains("what did we decide")
                || value.contains("we discussed") || value.contains("remember when")
                || value.contains("from our last") || value.contains("in a previous");
    }

    public void dismissSemanticMemorySuggestion() {
        preferences.putBoolean("semantic_prompt_dismissed", true);
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        generationToken++;
        preparationToken++;
        if (generating) api.cancel();
        generating = false;
        preparing = false;
        generationConversationId = null;
        preparingConversationId = null;
        draft.setLength(0);
    }
}
