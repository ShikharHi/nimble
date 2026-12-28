package com.personalai.app.ui.memory;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.personalai.app.AppDb;
import com.personalai.app.memory.MemoryManager;
import com.personalai.app.ui.components.AppTextField;

import java.util.concurrent.Executor;

/** Owns the memory screen composition and its dialogs; MemoryManager owns background work. */
public final class MemoryScreenController {
    public interface Listener {
        void onBack();
        void onOpenConversation(String conversationId);
        void onInstallModel();
        void onExport();
        void onImport();
        void onToast(String message);
    }

    private final Activity activity;
    private final AppDb database;
    private final MemoryManager memoryManager;
    private final Executor backgroundExecutor;
    private final int background, surface, surfaceHigh, border, textColor, mutedColor, accentColor;
    private final int dangerColor;
    private final Listener listener;
    private MemoryListView listView;
    private MemoryScreen screen;
    private String selectedCategory = "All";

    public MemoryScreenController(Activity activity, AppDb database, MemoryManager memoryManager,
                                  Executor backgroundExecutor, int background, int surface,
                                  int surfaceHigh, int border, int textColor, int mutedColor,
                                  int accentColor, int dangerColor, Listener listener) {
        this.activity = activity;
        this.database = database;
        this.memoryManager = memoryManager;
        this.backgroundExecutor = backgroundExecutor;
        this.background = background;
        this.surface = surface;
        this.surfaceHigh = surfaceHigh;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.dangerColor = dangerColor;
        this.listener = listener;
    }

    public android.view.View show(boolean recallEnabled, boolean automaticSaveEnabled,
                                  boolean semanticEnabled, String initialStatus, String initialCategory) {
        listView = new MemoryListView(activity, surface, border, textColor, mutedColor,
                accentColor, dangerColor, new MemoryListView.DataSource() {
                    @Override public java.util.List<AppDb.Memory> search(String query) {
                        return database.memories(query);
                    }
                    @Override public String conversationTitle(String id) {
                        return database.conversationTitle(id);
                    }
                }, new MemoryListView.Listener() {
                    @Override public void onTogglePin(AppDb.Memory memory) {
                        database.toggleMemoryPin(memory.id, !memory.pinned);
                        refresh();
                    }
                    @Override public void onEdit(AppDb.Memory memory) { editMemory(memory); }
                    @Override public void onDelete(AppDb.Memory memory) {
                        new AlertDialog.Builder(activity).setMessage("Delete this memory?")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Delete", (dialog, which) -> {
                                    database.deleteMemory(memory.id);
                                    refresh();
                                }).show();
                    }
                    @Override public void onOpenSource(AppDb.Memory memory) {
                        if (memory.sourceId != null && !memory.sourceId.isEmpty()) {
                            listener.onOpenConversation(memory.sourceId);
                        }
                    }
                });

        selectedCategory = initialCategory == null ? "All" : initialCategory;
        screen = new MemoryScreen(activity, background, surface, surfaceHigh, border,
                textColor, mutedColor, accentColor, dangerColor,
                recallEnabled, automaticSaveEnabled, semanticEnabled,
                memoryManager.isModelInstalled(),
                initialStatus == null ? "Memory is ready." : initialStatus,
                initialCategory == null ? "All" : initialCategory,
                listView, new MemoryScreen.Listener() {
                    @Override public void onBack() { listener.onBack(); }
                    @Override public void onAddMemory() { editMemory(null); }
                    @Override public void onSearchChanged(String query) { refresh(); }
                    @Override public void onCategoryChanged(String category) {
                        selectedCategory = category;
                        refresh();
                    }
                    @Override public void onMemoryRecallChanged(boolean enabled) {
                        memoryManager.setRecallEnabled(enabled);
                    }
                    @Override public void onAutomaticSaveChanged(boolean enabled) {
                        memoryManager.setAutomaticSaveEnabled(enabled);
                    }
                    @Override public void onSemanticRetrievalChanged(boolean enabled) {
                        setSemanticRetrieval(enabled);
                    }
                    @Override public void onEmbeddingModelAction() {
                        showEmbeddingModelAction();
                    }
                    @Override public void onExport() { listener.onExport(); }
                    @Override public void onImport() { listener.onImport(); }
                    @Override public void onClearAll() { confirmClearAll(); }
                });
        refresh();
        return screen.view();
    }

    public void refresh() {
        if (screen == null || listView == null) return;
        listView.refresh(screen.searchField().getText().toString(), screen.categoryFilter());
    }

    public void refreshWorkStatus(Executor callbackExecutor) {
        memoryManager.refreshWorkStatus(callbackExecutor, message -> activity.runOnUiThread(() -> {
            if (!activity.isFinishing() && screen != null) screen.setStatus(message);
        }));
    }

    public void setStatus(String message) {
        if (screen != null) screen.setStatus(message);
    }

    public void setEmbeddingModelInstalled(boolean installed) {
        if (screen != null) screen.setEmbeddingModelInstalled(installed);
    }

    public void setSemanticChecked(boolean checked) {
        if (screen != null) screen.setSemanticChecked(checked);
    }

    public String categoryFilter() {
        return screen == null ? selectedCategory : screen.categoryFilter();
    }

    private void setSemanticRetrieval(boolean enabled) {
        if (!enabled) {
            memoryManager.setSemanticRetrievalEnabled(false);
            return;
        }
        if (!memoryManager.isModelInstalled()) {
            setSemanticChecked(false);
            new AlertDialog.Builder(activity)
                    .setTitle("Install local semantic model?")
                    .setMessage("Download the quantized MiniLM embedding model (about 23 MB). It runs entirely on this phone. Keyword search works without this optional download.")
                    .setNegativeButton("Not now", null)
                    .setPositiveButton("Download", (dialog, which) -> listener.onInstallModel())
                    .show();
            return;
        }
        memoryManager.setSemanticRetrievalEnabled(true);
        memoryManager.indexExistingAsync(backgroundExecutor, count -> activity.runOnUiThread(() -> {
            if (activity.isFinishing()) return;
            setStatus("Semantic memory ready");
            listener.onToast("Indexed " + count + " saved memories on this device.");
        }));
    }

    private void showEmbeddingModelAction() {
        if (!memoryManager.isModelInstalled()) {
            listener.onInstallModel();
            return;
        }
        new AlertDialog.Builder(activity).setTitle("Remove local embedding model?")
                .setMessage("This removes the model files and semantic vectors. Saved memories and keyword recall stay available.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> {
                    memoryManager.removeModel();
                    setEmbeddingModelInstalled(false);
                    setSemanticChecked(false);
                    setStatus("Local model removed · keyword memory remains available.");
                    refresh();
                    listener.onToast("Local model removed. Keyword recall is still available.");
                }).show();
    }

    private void confirmClearAll() {
        new AlertDialog.Builder(activity).setTitle("Clear all personal memory?")
                .setMessage("This deletes saved facts and episodic conversation summaries. Chat messages remain in your conversations.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear", (dialog, which) -> {
                    memoryManager.clearAll();
                    refresh();
                    setStatus("Your personal memory is empty.");
                    listener.onToast("Personal memory cleared.");
                }).show();
    }

    private void editMemory(AppDb.Memory memory) {
        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(2), dp(4), dp(2), dp(8));
        EditText category = AppTextField.create(activity,
                memory == null ? "Personal" : memory.category, false,
                textColor, mutedColor, surfaceHigh, border);
        category.setHint("Category");
        EditText content = AppTextField.create(activity,
                memory == null ? "" : memory.content, true,
                textColor, mutedColor, surfaceHigh, border);
        content.setHint("A concise fact to remember");
        form.addView(category, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(-1, -2);
        contentParams.topMargin = dp(8);
        form.addView(content, contentParams);

        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(memory == null ? "Add memory" : "Edit memory")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    String fact = content.getText().toString().trim();
                    if (fact.isEmpty()) {
                        listener.onToast("Memory cannot be empty.");
                        return;
                    }
                    String group = category.getText().toString().trim();
                    if (group.isEmpty()) group = "Other";
                    if (memory == null) {
                        if (!database.saveMemory(group, fact, "")) {
                            listener.onToast("That memory is already saved.");
                            return;
                        }
                        memoryManager.queueEmbedding(backgroundExecutor,
                                database.findMemoryId(fact, ""), fact);
                    } else {
                        database.updateMemory(memory.id, group, fact);
                        memoryManager.queueEmbedding(backgroundExecutor, memory.id, fact);
                    }
                    listener.onToast("Memory saved.");
                    refresh();
                });
        if (memory != null) {
            builder.setNeutralButton(memory.pinned ? "Unpin" : "Pin", (dialog, which) -> {
                database.toggleMemoryPin(memory.id, !memory.pinned);
                refresh();
            });
            builder.setNegativeButton("Delete", (dialog, which) ->
                    new AlertDialog.Builder(activity).setMessage("Delete this saved memory?")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", (confirm, selected) -> {
                                database.deleteMemory(memory.id);
                                refresh();
                            }).show());
        }
        builder.show();
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
