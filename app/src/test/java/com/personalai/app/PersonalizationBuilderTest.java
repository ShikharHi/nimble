package com.personalai.app;

import com.personalai.app.core.PersonalizationBuilder;
import com.personalai.app.data.preferences.AppPreferences;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public final class PersonalizationBuilderTest {
    @Test public void combinesPersonalPreferencesAndProviderInstructions() {
        AppPreferences preferences = new AppPreferences(RuntimeEnvironment.getApplication());
        preferences.shared().edit().clear()
                .putString("ai_name", "Companion")
                .putString("preferred_name", "Sir")
                .putString("personality", "Warm and precise")
                .putBoolean("detailed_responses", true)
                .apply();
        ApiConfig config = new ApiConfig();
        config.systemPrompt = "Keep answers grounded.";

        PersonalizationBuilder.apply(config, preferences);

        assertTrue(config.systemPrompt.contains("You are Companion"));
        assertTrue(config.systemPrompt.contains("Address the user as Sir"));
        assertTrue(config.systemPrompt.contains("Warm and precise"));
        assertTrue(config.systemPrompt.contains("step-by-step"));
        assertTrue(config.systemPrompt.contains("Keep answers grounded."));
    }
}
