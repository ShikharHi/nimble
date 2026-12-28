package com.personalai.app.ui.conversations;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.personalai.app.AppDb;
import com.personalai.app.ChatMessage;
import com.personalai.app.ui.components.AppTextField;

import java.util.List;

/** Owns conversation screen composition, search, and conversation action dialogs. */
public final class ConversationScreenController {
    public interface Listener {
        void onBack();
        void onNewChat();
        void onMemory();
        void onSettings();
        void onSelectConversation(String id);
        void onFilterChanged(String filter);
        void onSearchResult(String conversationId, long messageId);
        void onCancelGeneration(String id);
        void onCurrentConversationRemoved();
        void onToast(String message);
    }

    private final Activity activity;
    private final AppDb database;
    private final int background, surface, surfaceHigh, border, textColor, mutedColor, accentColor;
    private final Listener listener;
    private ConversationsScreen screen;

    public ConversationScreenController(Activity activity, AppDb database, int background,
                                        int surface, int surfaceHigh, int border, int textColor,
                                        int mutedColor, int accentColor, Listener listener) {
        this.activity = activity;
        this.database = database;
        this.background = background;
        this.surface = surface;
        this.surfaceHigh = surfaceHigh;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.listener = listener;
    }

    public View show(String currentConversationId, String initialFilter) {
        screen = new ConversationsScreen(activity, background, surface, surfaceHigh, border,
                textColor, mutedColor, accentColor, initialFilter,
                () -> database.conversations(true), new ConversationsScreen.Listener() {
                    @Override public void onBack() { listener.onBack(); }
                    @Override public void onNewChat() { listener.onNewChat(); }
                    @Override public void onMemory() { listener.onMemory(); }
                    @Override public void onSettings() { listener.onSettings(); }
                    @Override public void onSearchAllMessages() { showGlobalSearch(); }
                    @Override public void onFilterChanged(String filter) {
                        ConversationScreenController.this.listener.onFilterChanged(filter);
                        refresh();
                    }
                    @Override public void onSelectConversation(AppDb.Conversation item) {
                        if (item.archived) database.unarchive(item.id);
                        listener.onSelectConversation(item.id);
                    }
                    @Override public void onConversationLongPress(AppDb.Conversation item) {
                        showConversationActions(item, currentConversationId);
                    }
                });
        return screen.view();
    }

    public void refresh() {
        if (screen != null) screen.refresh();
    }

    private void showConversationActions(AppDb.Conversation item, String currentConversationId) {
        String[] actions = {
                item.pinned ? "Unpin" : "Pin",
                "Rename",
                item.archived ? "Unarchive" : "Archive",
                "Delete",
                "Export as Markdown"
        };
        new AlertDialog.Builder(activity).setTitle(item.title).setItems(actions, (dialog, which) -> {
            switch (which) {
                case 0:
                    database.togglePin(item.id, !item.pinned);
                    refresh();
                    break;
                case 1:
                    renameConversation(item);
                    break;
                case 2:
                    if (item.archived) {
                        database.unarchive(item.id);
                        refresh();
                    } else {
                        database.archive(item.id);
                        if (item.id.equals(currentConversationId)) {
                            listener.onCancelGeneration(item.id);
                            listener.onCurrentConversationRemoved();
                        } else {
                            refresh();
                        }
                    }
                    break;
                case 3:
                    new AlertDialog.Builder(activity)
                            .setMessage("Delete this conversation and its messages?")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", (confirmDialog, selected) -> {
                                listener.onCancelGeneration(item.id);
                                database.deleteConversation(item.id);
                                if (item.id.equals(currentConversationId)) {
                                    listener.onCurrentConversationRemoved();
                                } else {
                                    refresh();
                                }
                            }).show();
                    break;
                case 4:
                    exportConversation(item);
                    break;
                default:
                    break;
            }
        }).show();
    }

    private void renameConversation(AppDb.Conversation item) {
        EditText field = AppTextField.create(activity, item.title, false,
                textColor, mutedColor, surfaceHigh, border);
        new AlertDialog.Builder(activity).setTitle("Rename conversation").setView(field)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    String title = field.getText().toString().trim();
                    if (!title.isEmpty()) database.rename(item.id, title);
                    refresh();
                }).show();
    }

    private void showGlobalSearch() {
        EditText query = AppTextField.create(activity, "", false,
                textColor, mutedColor, surfaceHigh, border);
        query.setHint("Search messages and conversations");
        new AlertDialog.Builder(activity).setTitle("Search").setView(query)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Search", (dialog, which) -> {
                    List<AppDb.SearchResult> results =
                            database.searchMessageResults(query.getText().toString());
                    if (results.isEmpty()) {
                        listener.onToast("No matching messages.");
                    } else {
                        String[] labels = new String[results.size()];
                        for (int i = 0; i < results.size(); i++) {
                            AppDb.SearchResult result = results.get(i);
                            String snippet = result.content.replaceAll("\\s+", " ").trim();
                            if (snippet.length() > 120) snippet = snippet.substring(0, 117) + "…";
                            labels[i] = result.conversationTitle + "\\n" + snippet;
                        }
                        new AlertDialog.Builder(activity).setTitle("Search results")
                                .setItems(labels, (resultDialog, selected) -> {
                                    AppDb.SearchResult result = results.get(selected);
                                    listener.onSearchResult(result.conversationId, result.messageId);
                                })
                                .setPositiveButton("Done", null).show();
                    }
                }).show();
    }

    private void exportConversation(AppDb.Conversation item) {
        StringBuilder markdown = new StringBuilder("# ").append(item.title).append("\n\n");
        for (ChatMessage message : database.messages(item.id, 5000)) {
            markdown.append("## ")
                    .append("assistant".equals(message.role) ? "Personal AI" : "You")
                    .append("\n\n")
                    .append(message.content)
                    .append("\n\n");
        }
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/markdown");
        share.putExtra(Intent.EXTRA_SUBJECT, item.title);
        share.putExtra(Intent.EXTRA_TEXT, markdown.toString());
        activity.startActivity(Intent.createChooser(share, "Export conversation"));
    }
}
