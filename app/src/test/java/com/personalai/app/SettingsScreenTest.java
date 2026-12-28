package com.personalai.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import com.personalai.app.ui.settings.SettingsScreen;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w320dp-h480dp")
public final class SettingsScreenTest {
    @Test public void compactSettingsScreenShowsAllPrimarySections() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SettingsScreen screen = new SettingsScreen(activity, 0xff212121, 0xff2a2a2a,
                0xff303030, 0xff424242, 0xffeeeeee, 0xffaaaaaa, 0xffeeeeee,
                values(), "Example provider", new CapturingListener());

        assertNotNull(findText(screen.view(), "PERSONALIZATION"));
        assertNotNull(findText(screen.view(), "RESPONSE"));
        assertNotNull(findText(screen.view(), "APPEARANCE"));
        assertNotNull(findText(screen.view(), "YOUR DATA"));
        assertNotNull(findText(screen.view(), "Save changes"));
        assertNotNull(findText(screen.view(), "Example provider"));
    }

    @Test public void saveReturnsEditedSettingsToHost() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        CapturingListener listener = new CapturingListener();
        SettingsScreen screen = new SettingsScreen(activity, 0xff212121, 0xff2a2a2a,
                0xff303030, 0xff424242, 0xffeeeeee, 0xffaaaaaa, 0xffeeeeee,
                values(), "Example provider", listener);

        EditText name = findField(screen.view(), "The name shown for your assistant");
        assertNotNull(name);
        name.setText("My Assistant");
        findText(screen.view(), "Save changes").performClick();

        assertEquals("My Assistant", listener.saved.assistantName);
    }

    private SettingsScreen.Values values() {
        SettingsScreen.Values values = new SettingsScreen.Values();
        values.assistantName = "Personal AI";
        values.preferredName = "";
        values.personality = "Helpful and honest.";
        return values;
    }

    private TextView findText(View view, String value) {
        if (view instanceof TextView && value.equals(((TextView) view).getText().toString())) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findText(group.getChildAt(i), value);
                if (found != null) return found;
            }
        }
        return null;
    }

    private EditText findField(View view, String hint) {
        if (view instanceof EditText && hint.equals(((EditText) view).getHint().toString())) {
            return (EditText) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                EditText found = findField(group.getChildAt(i), hint);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static final class CapturingListener implements SettingsScreen.Listener {
        SettingsScreen.Values saved;
        @Override public void onBack() {}
        @Override public void onOpenProviders() {}
        @Override public void onOpenMemory() {}
        @Override public void onSave(SettingsScreen.Values values) { saved = values; }
    }
}
