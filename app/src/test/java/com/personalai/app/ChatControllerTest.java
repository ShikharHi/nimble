package com.personalai.app;

import com.personalai.app.chat.ChatController;
import com.personalai.app.data.preferences.AppPreferences;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.concurrent.Executor;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public final class ChatControllerTest {
    private AppDb database;
    private LocalEmbeddingEngine embeddings;
    private ChatController controller;
    private CapturingListener listener;

    @Before public void setUp() {
        RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db");
        database = new AppDb(RuntimeEnvironment.getApplication());
        AppPreferences preferences = new AppPreferences(RuntimeEnvironment.getApplication());
        preferences.shared().edit().clear().apply();
        embeddings = new LocalEmbeddingEngine(RuntimeEnvironment.getApplication());
        Executor direct = Runnable::run;
        listener = new CapturingListener();
        controller = new ChatController(database, new OpenAiClient(), embeddings,
                preferences, direct, direct, listener);
    }

    @After public void tearDown() {
        if (controller != null) controller.close();
        if (embeddings != null) embeddings.close();
        if (database != null) database.close();
        RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db");
    }

    @Test public void missingProviderTokenIsRejectedBeforeRequestPreparation() {
        ApiConfig config = provider();
        String conversationId = database.createConversation();
        database.addMessage(conversationId, "user", "Hello");

        controller.generate(config, conversationId);

        assertEquals("Add an API token in provider settings.", listener.toast);
        assertFalse(controller.isPreparing());
        assertFalse(controller.isGenerating());
    }

    @Test public void noUserTurnIsRejectedWithoutStartingGeneration() {
        ApiConfig config = provider();
        config.token = "test-token";
        String conversationId = database.createConversation();

        controller.generate(config, conversationId);

        assertEquals("There is no user message to send.", listener.toast);
        assertFalse(controller.isPreparing());
        assertFalse(controller.isGenerating());
    }

    @Test public void closeInvalidatesFurtherGenerationRequests() {
        controller.close();
        ApiConfig config = provider();
        config.token = "test-token";
        String conversationId = database.createConversation();
        database.addMessage(conversationId, "user", "Hello");

        controller.generate(config, conversationId);

        assertFalse(controller.isPreparing());
        assertFalse(controller.isGenerating());
        assertTrue(listener.toast == null);
    }

    @Test public void cancellingDuringPreparationPreventsStaleGeneration() {
        controller.close();
        List<Runnable> queued = new ArrayList<>();
        listener = new CapturingListener();
        Executor queuedExecutor = queued::add;
        controller = new ChatController(database, new OpenAiClient(), embeddings,
                new AppPreferences(RuntimeEnvironment.getApplication()),
                queuedExecutor, Runnable::run, listener);
        ApiConfig config = provider();
        config.token = "test-token";
        String conversationId = database.createConversation();
        database.addMessage(conversationId, "user", "Hello");

        controller.generate(config, conversationId);

        assertTrue(controller.isPreparing());
        assertTrue(controller.isPreparingForConversation(conversationId));
        assertFalse(controller.isPreparingForConversation("another-chat"));
        assertTrue(controller.isPreparingForOtherConversation("another-chat"));
        assertEquals(1, queued.size());

        controller.cancelForConversation(conversationId);
        assertFalse(controller.isPreparing());
        queued.get(0).run();

        assertFalse(controller.isGenerating());
        assertEquals(null, listener.toast);
    }

    @Test public void stopCancelsContextPreparation() {
        controller.close();
        List<Runnable> queued = new ArrayList<>();
        listener = new CapturingListener();
        Executor queuedExecutor = queued::add;
        controller = new ChatController(database, new OpenAiClient(), embeddings,
                new AppPreferences(RuntimeEnvironment.getApplication()),
                queuedExecutor, Runnable::run, listener);
        ApiConfig config = provider();
        config.token = "test-token";
        String conversationId = database.createConversation();
        database.addMessage(conversationId, "user", "Hello");

        controller.generate(config, conversationId);
        assertTrue(controller.isPreparing());

        controller.stop();

        assertFalse(controller.isPreparing());
        assertFalse(controller.isGenerating());
        assertEquals("Preparation stopped", listener.status);
        queued.get(0).run();
        assertFalse(controller.isGenerating());
    }

    @Test public void submittedTurnContinuesAfterLeavingConversationDuringPreparation() {
        controller.close();
        List<Runnable> queued = new ArrayList<>();
        listener = new CapturingListener();
        Executor queuedExecutor = queued::add;
        controller = new ChatController(database, new OpenAiClient(), embeddings,
                new AppPreferences(RuntimeEnvironment.getApplication()),
                queuedExecutor, Runnable::run, listener);
        ApiConfig config = provider();
        config.token = "test-token";
        config.baseUrl = "http://127.0.0.1:1/v1";
        String conversationId = database.createConversation();
        database.addMessage(conversationId, "user", "Hello");

        controller.generate(config, conversationId);
        assertTrue(controller.isPreparing());
        listener.visible = false;
        queued.get(0).run();

        assertFalse(controller.isPreparing());
        assertTrue(controller.isGenerating());
        assertEquals(0, listener.started);
        controller.close();
    }

    private ApiConfig provider() {
        ApiConfig config = new ApiConfig();
        config.id = "provider-test";
        config.name = "Test";
        config.baseUrl = "https://example.com/v1";
        config.model = "test-model";
        return config;
    }

    private static final class CapturingListener implements ChatController.Listener {
        String toast;
        String status;
        boolean visible = true;
        int started;
        @Override public boolean isConversationVisible(String id) { return visible; }
        @Override public void onStateChanged(boolean preparing, boolean generating) {}
        @Override public void onStatus(String status) { this.status = status; }
        @Override public void onToast(String message) { toast = message; }
        @Override public void onSemanticMemorySuggestion(String lastUserMessage) {}
        @Override public void onAssistantStarted() { started++; }
        @Override public void onAssistantText(String fullText) {}
        @Override public void onAssistantCompleted(String content, long messageId) {}
        @Override public void onAssistantEmpty() {}
        @Override public void onAssistantFailed(String partialContent, long messageId, String error) {}
        @Override public void onScrollToBottom() {}
        @Override public void onQueueMemoryExtraction(ApiConfig config, String conversationId) {}
        @Override public void onTitleRefresh() {}
    }
}
