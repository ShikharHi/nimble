package com.personalai.app.ui.providers;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;

import com.personalai.app.ApiConfig;
import com.personalai.app.OpenAiClient;
import com.personalai.app.data.repositories.ProviderRepository;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.UUID;
import java.util.concurrent.Executor;

/** Provider list, editor flow, connection test, and confirmation dialogs. */
public final class ProviderScreenController {
    public interface Listener {
        void onBack();
        void onActivated(ApiConfig config);
        void onSaved();
        void onToast(String message);
    }

    private final Activity activity;
    private final ProviderRepository repository;
    private final Executor backgroundExecutor;
    private final int background, surface, border, textColor, mutedColor, accentColor;
    private final Listener listener;

    public ProviderScreenController(Activity activity, ProviderRepository repository,
                                    Executor backgroundExecutor, int background, int surface,
                                    int border, int textColor, int mutedColor, int accentColor,
                                    Listener listener) {
        this.activity = activity;
        this.repository = repository;
        this.backgroundExecutor = backgroundExecutor;
        this.background = background;
        this.surface = surface;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.listener = listener;
    }

    public View show() {
        ProvidersScreen screen = new ProvidersScreen(activity, background, surface, border,
                textColor, mutedColor, accentColor, repository.all(), repository.activeId(),
                new ProvidersScreen.Listener() {
                    @Override public void onBack() { listener.onBack(); }
                    @Override public void onAddProvider() { createProvider(); }
                    @Override public void onUseProvider(ApiConfig config) { activate(config); }
                    @Override public void onEditProvider(ApiConfig config) { editProvider(config, false); }
                    @Override public void onMore(ApiConfig config) { showActions(config); }
                });
        return screen.view();
    }

    private void activate(ApiConfig config) {
        repository.setActiveId(config.id);
        listener.onActivated(config);
    }

    private void createProvider() {
        ApiConfig config = new ApiConfig();
        config.id = UUID.randomUUID().toString();
        config.name = "My provider";
        config.baseUrl = "";
        config.model = "";
        config.systemPrompt = "";
        config.headers = "";
        editProvider(config, true);
    }

    private void showActions(ApiConfig config) {
        new AlertDialog.Builder(activity).setTitle(config.name)
                .setItems(new String[]{"Use provider", "Edit", "Test connection", "Delete"},
                        (dialog, action) -> {
                            if (action == 0) {
                                activate(config);
                            } else if (action == 1) {
                                editProvider(config, false);
                            } else if (action == 2) {
                                testProvider(config);
                            } else {
                                confirmDelete(config);
                            }
                        }).show();
    }

    private void confirmDelete(ApiConfig config) {
        new AlertDialog.Builder(activity).setMessage("Remove " + config.name + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> {
                    repository.delete(config.id);
                    listener.onSaved();
                }).show();
    }

    private void editProvider(ApiConfig source, boolean create) {
        ApiConfig config = copy(source);
        try {
            config.token = repository.readToken(source.id);
        } catch (Exception error) {
            listener.onToast("Could not read the saved token: "
                    + (error.getMessage() == null ? "unknown error" : error.getMessage()));
            return;
        }
        new ProviderEditor(activity, config, create, background, surface, border,
                textColor, mutedColor, accentColor, new ProviderEditor.Listener() {
            @Override public void onSave(ApiConfig saved) throws Exception {
                repository.save(saved);
                if (repository.activeId().isEmpty() || create) repository.setActiveId(saved.id);
                listener.onSaved();
                listener.onToast("Provider saved.");
            }

            @Override public void onTest(ApiConfig test) {
                testProvider(test);
            }
        }).show();
    }

    private void testProvider(ApiConfig config) {
        if (config.token == null || config.token.trim().isEmpty()) {
            listener.onToast("Add an API token first.");
            return;
        }
        listener.onToast("Testing provider…");
        try {
            backgroundExecutor.execute(() -> {
                try {
                    JSONArray messages = new JSONArray();
                    messages.put(new JSONObject().put("role", "user")
                            .put("content", "Reply with the word OK."));
                    new OpenAiClient().complete(config, messages);
                    activity.runOnUiThread(() -> {
                        if (!activity.isFinishing()) listener.onToast("Connection successful.");
                    });
                } catch (Exception error) {
                    String message = error.getMessage() == null
                            ? "Connection failed." : error.getMessage();
                    activity.runOnUiThread(() -> {
                        if (!activity.isFinishing()) listener.onToast("Connection failed: " + message);
                    });
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException error) {
            listener.onToast("Could not start the connection test.");
        }
    }

    private ApiConfig copy(ApiConfig source) {
        ApiConfig config = new ApiConfig();
        config.id = source.id;
        config.name = source.name;
        config.baseUrl = source.baseUrl;
        config.model = source.model;
        config.systemPrompt = source.systemPrompt;
        config.headers = source.headers;
        config.temperature = source.temperature;
        config.maxTokens = source.maxTokens;
        config.contextWindow = source.contextWindow;
        config.timeoutSeconds = source.timeoutSeconds;
        config.streaming = source.streaming;
        return config;
    }
}
