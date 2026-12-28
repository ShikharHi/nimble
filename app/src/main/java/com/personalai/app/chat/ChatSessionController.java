package com.personalai.app.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import com.personalai.app.ApiConfig;
import com.personalai.app.AppDb;
import com.personalai.app.ChatMessage;
import com.personalai.app.OpenAiClient;
import com.personalai.app.data.preferences.AppPreferences;
import com.personalai.app.data.repositories.ProviderRepository;
import com.personalai.app.core.PersonalizationBuilder;
import com.personalai.app.ui.chat.ChatScreen;
import com.personalai.app.ui.chat.MessageAdapter;
import com.personalai.app.ui.components.AppTextField;

import io.noties.markwon.Markwon;

import java.util.List;
import java.util.concurrent.Executor;

/** Chat screen composition and user interaction; generation state is owned by ChatController. */
public final class ChatSessionController implements AutoCloseable {
    public interface Listener {
        String activeConversationId();
        void onOpenNavigation();
        void onOpenProviders();
        void onToast(String message);
        void onSemanticMemorySuggestion(String userMessage);
        void onQueueMemoryExtraction(ApiConfig config, String conversationId);
    }

    private final Activity activity;
    private final AppDb database;
    private final ProviderRepository providers;
    private final ChatController chatController;
    private final AppPreferences preferences;
    private final Listener listener;
    private int background, surfaceHigh, border, userBubble, textColor, mutedColor, accentColor;
    private Markwon markdown;

    private ChatScreen screen;
    private MessageAdapter adapter;
    private TextView streamingAssistantView;
    private boolean closed;

    public ChatSessionController(Activity activity, AppDb database, ProviderRepository providers,
                                 OpenAiClient api, com.personalai.app.LocalEmbeddingEngine embeddings,
                                 AppPreferences preferences, Executor backgroundExecutor,
                                 int background, int surfaceHigh, int border, int userBubble,
                                 int textColor, int mutedColor, int accentColor,
                                 Markwon markdown, Listener listener) {
        this.activity = activity;
        this.database = database;
        this.providers = providers;
        this.preferences = preferences;
        this.background = background;
        this.surfaceHigh = surfaceHigh;
        this.border = border;
        this.userBubble = userBubble;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.markdown = markdown;
        this.listener = listener;

        chatController = new ChatController(database, api, embeddings, preferences,
                backgroundExecutor, activity::runOnUiThread, new ChatController.Listener() {
            @Override public boolean isConversationVisible(String id) {
                return !closed && id != null && id.equals(listener.activeConversationId());
            }
            @Override public void onStateChanged(boolean preparing, boolean generating) {
                updateSendButton();
            }
            @Override public void onStatus(String status) { setStatus(status); }
            @Override public void onToast(String message) { listener.onToast(message); }
            @Override public void onSemanticMemorySuggestion(String lastUserMessage) {
                listener.onSemanticMemorySuggestion(lastUserMessage);
            }
            @Override public void onAssistantStarted() {
                if (adapter != null) {
                    streamingAssistantView = adapter.addMessageBubble(
                            "assistant", "", System.currentTimeMillis(), false);
                }
            }
            @Override public void onAssistantText(String fullText) {
                if (streamingAssistantView != null) {
                    streamingAssistantView.setText(fullText);
                    scrollToBottom();
                }
            }
            @Override public void onAssistantCompleted(String content, long messageId) {
                if (streamingAssistantView != null) {
                    if (markdown != null) markdown.setMarkdown(streamingAssistantView, content);
                    if (adapter != null) adapter.attachMessageActions(
                            streamingAssistantView, "assistant", content, messageId);
                }
                streamingAssistantView = null;
            }
            @Override public void onAssistantEmpty() {
                if (streamingAssistantView != null) {
                    streamingAssistantView.setText("The provider returned an empty response.");
                }
                streamingAssistantView = null;
            }
            @Override public void onAssistantFailed(String partial, long messageId, String error) {
                if (streamingAssistantView != null) {
                    if (!partial.isEmpty() && markdown != null) {
                        markdown.setMarkdown(streamingAssistantView, partial);
                    } else {
                        streamingAssistantView.setText((partial.isEmpty() ? "" : partial + "\n\n")
                                + "Request failed: " + error);
                    }
                    if (adapter != null) adapter.attachMessageActions(
                            streamingAssistantView, "assistant", partial, messageId);
                }
                streamingAssistantView = null;
            }
            @Override public void onScrollToBottom() { scrollToBottom(); }
            @Override public void onQueueMemoryExtraction(ApiConfig config, String conversationId) {
                listener.onQueueMemoryExtraction(config, conversationId);
            }
            @Override public void onTitleRefresh() { refreshTitle(listener.activeConversationId()); }
        });
    }

    public void updateTheme(int background, int surfaceHigh, int border, int userBubble,
                            int textColor, int mutedColor, int accentColor, Markwon markdown) {
        this.background = background;
        this.surfaceHigh = surfaceHigh;
        this.border = border;
        this.userBubble = userBubble;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.markdown = markdown;
    }

    public View build(String conversationId) {
        streamingAssistantView = null;
        screen = new ChatScreen(activity, background, surfaceHigh, border,
                textColor, mutedColor, accentColor, new ChatScreen.Listener() {
                    @Override public void onOpenNavigation() { listener.onOpenNavigation(); }
                    @Override public void onSendOrStop() {
                        if (chatController.isGenerating()) stop();
                        else sendMessage(listener.activeConversationId());
                    }
                });
        adapter = new MessageAdapter(activity, screen.messageContainer(), screen.composer(),
                markdown, background, surfaceHigh, userBubble, textColor, mutedColor, accentColor,
                new MessageAdapter.Listener() {
                    @Override public void onCopy(String content) {
                        ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(
                                Context.CLIPBOARD_SERVICE);
                        if (clipboard != null) {
                            clipboard.setPrimaryClip(ClipData.newPlainText("Message", content));
                            listener.onToast("Copied to clipboard");
                        }
                    }
                    @Override public void onRegenerate(long messageId) {
                        regenerate(listener.activeConversationId(), messageId);
                    }
                    @Override public void onEditUserMessage(String content, long messageId) {
                        editUserMessage(listener.activeConversationId(), content, messageId);
                    }
                });
        refreshTitle(conversationId);
        return screen.view();
    }

    public void sendMessage(String conversationId) {
        if (chatController.isPreparing() || chatController.isGenerating()) {
            listener.onToast("Wait for the current response to finish.");
            return;
        }
        if (screen == null) return;
        String value = screen.composer().getText().toString().trim();
        if (value.isEmpty()) return;
        ApiConfig config = activeConfig();
        if (config == null || config.baseUrl == null || config.baseUrl.trim().isEmpty()
                || config.model == null || config.model.trim().isEmpty()
                || config.token == null || config.token.trim().isEmpty()) {
            listener.onToast("Add an API provider and token in provider settings before sending.");
            listener.onOpenProviders();
            return;
        }
        if (conversationId == null || conversationId.trim().isEmpty()) {
            listener.onToast("There is no active conversation.");
            return;
        }
        database.addMessage(conversationId, "user", value);
        screen.composer().setText("");
        hideKeyboard();
        refreshMessages(conversationId, -1L);
        PersonalizationBuilder.apply(config, preferences);
        chatController.generate(config, conversationId);
    }


    private void regenerate(String conversationId, long assistantMessageId) {
        if (chatController.isGenerating() || chatController.isPreparing()) {
            listener.onToast("Stop the current response first.");
            return;
        }
        if (assistantMessageId <= 0
                || !database.removeAssistantMessageAndFollowing(conversationId, assistantMessageId)) {
            listener.onToast("That response is no longer available to regenerate.");
            return;
        }
        List<ChatMessage> remaining = database.messages(conversationId, 1);
        if (remaining.isEmpty() || !"user".equals(remaining.get(0).role)) {
            listener.onToast("There is no user message before that response.");
            refreshMessages(conversationId, -1L);
            return;
        }
        refreshMessages(conversationId, -1L);
        requestAssistant(conversationId);
    }

    private void editUserMessage(String conversationId, String current, long messageId) {
        if (chatController.isGeneratingForOtherConversation(conversationId)
                || chatController.isPreparingForOtherConversation(conversationId)) {
            listener.onToast("Wait for the other conversation's response to finish first.");
            return;
        }
        EditText input = AppTextField.create(activity, current, true,
                textColor, mutedColor, surfaceHigh, border);
        new AlertDialog.Builder(activity).setTitle("Edit message").setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Resend", (dialog, which) -> {
                    String updated = input.getText().toString().trim();
                    if (updated.isEmpty()) {
                        listener.onToast("Message cannot be empty.");
                        return;
                    }
                    chatController.cancelForConversation(conversationId);
                    if (!database.editUserMessageAndDeleteFollowing(conversationId, messageId, updated)) {
                        listener.onToast("That message is no longer available to edit.");
                        return;
                    }
                    refreshMessages(conversationId, -1L);
                    requestAssistant(conversationId);
                }).show();
    }

    private void requestAssistant(String conversationId) {
        ApiConfig config = activeConfig();
        if (config == null || config.baseUrl == null || config.baseUrl.trim().isEmpty()
                || config.model == null || config.model.trim().isEmpty()
                || config.token == null || config.token.trim().isEmpty()) {
            listener.onToast("Choose a provider with a valid endpoint, model, and API token.");
            listener.onOpenProviders();
            return;
        }
        PersonalizationBuilder.apply(config, preferences);
        chatController.generate(config, conversationId);
    }

    private ApiConfig activeConfig() {
        try {
            return providers.activeConfig();
        } catch (Exception error) {
            listener.onToast("Could not read the provider token.");
            return null;
        }
    }

    public void refreshMessages(String conversationId, long pendingSearchMessageId) {
        if (screen == null || adapter == null || conversationId == null) return;
        List<ChatMessage> visibleMessages = pendingSearchMessageId > 0
                ? database.messagesAroundMessage(conversationId, pendingSearchMessageId, 80, 80)
                : database.messages(conversationId, 160);
        adapter.render(visibleMessages);
        if (chatController.isGeneratingForConversation(conversationId)) {
            streamingAssistantView = adapter.addMessageBubble("assistant",
                    chatController.currentDraftText(), System.currentTimeMillis(), false);
        }
        refreshTitle(conversationId);
        if (pendingSearchMessageId > 0) {
            View row = adapter.rowForMessage(pendingSearchMessageId);
            if (row != null) {
                screen.messageScroll().post(() -> screen.messageScroll().smoothScrollTo(
                        0, Math.max(0, row.getTop() - dp(20))));
                return;
            }
        }
        scrollToBottom();
    }

    public void refreshTitle(String conversationId) {
        if (screen == null || conversationId == null) return;
        String title = database.conversationTitle(conversationId);
        if (title == null || title.trim().isEmpty()) title = "New chat";
        screen.titleView().setText(title);
        screen.subtitleView().setText(activeProviderSummary());
    }

    private String activeProviderSummary() {
        String id = providers.activeId();
        if (id == null || id.isEmpty()) return "No model connected · Open settings";
        for (ApiConfig config : providers.all()) {
            if (id.equals(config.id)) return config.name + " · " + config.model;
        }
        return "No model connected · Open settings";
    }

    public void setStatus(String status) {
        if (screen != null) screen.statusView().setText(status == null ? "" : status);
    }

    public void stop() {
        chatController.stop();
        streamingAssistantView = null;
    }

    public void cancelForConversation(String id) {
        chatController.cancelForConversation(id);
        if (id != null && id.equals(listener.activeConversationId())) streamingAssistantView = null;
    }

    public boolean isGenerating() { return chatController.isGenerating(); }
    public boolean isPreparing() { return chatController.isPreparing(); }
    public boolean isGeneratingForOtherConversation(String id) {
        return chatController.isGeneratingForOtherConversation(id);
    }

    public void dismissSemanticMemorySuggestion() {
        chatController.dismissSemanticMemorySuggestion();
    }

    private void updateSendButton() {
        if (screen == null) return;
        boolean generating = chatController.isGenerating();
        boolean preparing = chatController.isPreparing();
        android.widget.Button button = screen.sendButton();
        com.personalai.app.ui.components.AppButton.setIcon(
                button, generating ? "stop" : (preparing ? "pending" : "send"), background, activity);
        button.setContentDescription(generating ? "Stop response" : "Send message");
        button.setEnabled(!preparing);
        button.setTextSize(21);
        button.setTextColor(background);
        button.setBackground(round(generating ? Color.rgb(220, 120, 120) : accentColor, 22));
    }

    private void hideKeyboard() {
        try {
            ((InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(screen.composer().getWindowToken(), 0);
        } catch (Exception ignored) {
            // Keyboard state must not interrupt a persisted message send.
        }
    }

    private void scrollToBottom() {
        if (screen != null) screen.messageScroll().post(() ->
                screen.messageScroll().fullScroll(View.FOCUS_DOWN));
    }


    private GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        chatController.close();
        screen = null;
        adapter = null;
        streamingAssistantView = null;
    }
}
