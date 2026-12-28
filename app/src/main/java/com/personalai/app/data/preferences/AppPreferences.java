package com.personalai.app.data.preferences;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Central access to the app's existing preference file.
 *
 * The file name deliberately remains "MainActivity": Activity.getPreferences(MODE_PRIVATE)
 * uses the local activity class name, so changing it would silently reset existing settings.
 */
public final class AppPreferences {
    public static final String FILE_NAME = "MainActivity";
    private final SharedPreferences values;

    public AppPreferences(Context context) {
        values = context.getApplicationContext()
                .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE);
    }

    public String getString(String key, String fallback) {
        return values.getString(key, fallback);
    }

    public boolean getBoolean(String key, boolean fallback) {
        return values.getBoolean(key, fallback);
    }

    public int getInt(String key, int fallback) {
        return values.getInt(key, fallback);
    }

    public void putString(String key, String value) {
        values.edit().putString(key, value).apply();
    }

    public void putBoolean(String key, boolean value) {
        values.edit().putBoolean(key, value).apply();
    }

    public void remove(String key) {
        values.edit().remove(key).apply();
    }

    public SharedPreferences.Editor edit() {
        return values.edit();
    }

    /** Exposed for components that need a multi-key atomic preference update. */
    public SharedPreferences shared() {
        return values;
    }
}
