package com.personalai.app;

import com.personalai.app.data.preferences.AppPreferences;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public final class AppPreferencesTest {
    @Test public void keepsLegacyActivityPreferenceFileAndValues() {
        RuntimeEnvironment.getApplication().getSharedPreferences(
                AppPreferences.FILE_NAME, android.content.Context.MODE_PRIVATE).edit().clear().apply();
        AppPreferences first = new AppPreferences(RuntimeEnvironment.getApplication());
        first.putString("active_provider", "existing-provider");
        first.putBoolean("semantic_memory", true);

        AppPreferences reopened = new AppPreferences(RuntimeEnvironment.getApplication());

        assertEquals("MainActivity", AppPreferences.FILE_NAME);
        assertEquals("existing-provider", reopened.getString("active_provider", ""));
        assertTrue(reopened.getBoolean("semantic_memory", false));
    }
}
