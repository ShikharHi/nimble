package com.personalai.app.ui.settings;

import android.app.Activity;
import android.view.View;

import com.personalai.app.data.preferences.AppPreferences;

/** Settings presentation lifecycle and preference persistence, separate from Activity navigation. */
public final class SettingsScreenController {
    public interface Listener {
        void onBack();
        void onOpenProviders();
        void onOpenMemory();
        void onSaved(boolean lightThemeChanged);
    }

    private final Activity activity;
    private final AppPreferences preferences;
    private final int background, surface, surfaceHigh, border, textColor, mutedColor, accentColor;
    private final Listener listener;

    public SettingsScreenController(Activity activity, AppPreferences preferences,
                                    int background, int surface, int surfaceHigh, int border,
                                    int textColor, int mutedColor, int accentColor, Listener listener) {
        this.activity = activity;
        this.preferences = preferences;
        this.background = background;
        this.surface = surface;
        this.surfaceHigh = surfaceHigh;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.listener = listener;
    }

    public View show() {
        SettingsScreen.Values values = new SettingsScreen.Values();
        values.assistantName = preferences.getString("ai_name", "Personal AI");
        values.preferredName = preferences.getString("preferred_name", "");
        values.personality = preferences.getString(
                "personality", "Helpful, honest, warm, and conversational.");
        values.detailedResponses = preferences.getBoolean("detailed_responses", false);
        values.lightTheme = preferences.getBoolean("light_theme", false);

        SettingsScreen screen = new SettingsScreen(activity, background, surface, surfaceHigh,
                border, textColor, mutedColor, accentColor, values,
                preferences.getString("active_provider", "").isEmpty()
                        ? "No model connected" : "Manage your configured provider",
                new SettingsScreen.Listener() {
                    @Override public void onBack() { listener.onBack(); }
                    @Override public void onOpenProviders() { listener.onOpenProviders(); }
                    @Override public void onOpenMemory() { listener.onOpenMemory(); }
                    @Override public void onSave(SettingsScreen.Values saved) {
                        boolean themeChanged = saved.lightTheme != preferences.getBoolean("light_theme", false);
                        preferences.shared().edit()
                                .putString("ai_name", saved.assistantName)
                                .putString("preferred_name", saved.preferredName)
                                .putString("personality", saved.personality)
                                .putBoolean("detailed_responses", saved.detailedResponses)
                                .putBoolean("light_theme", saved.lightTheme)
                                .apply();
                        listener.onSaved(themeChanged);
                    }
                });
        return screen.view();
    }
}
