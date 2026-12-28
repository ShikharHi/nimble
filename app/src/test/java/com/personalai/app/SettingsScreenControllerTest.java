package com.personalai.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Switch;

import com.personalai.app.data.preferences.AppPreferences;
import com.personalai.app.ui.settings.SettingsScreenController;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w320dp-h480dp")
public final class SettingsScreenControllerTest {
    @Test public void settingsSavePersistsValuesAndSignalsThemeChange() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        AppPreferences preferences = new AppPreferences(activity);
        preferences.shared().edit().clear().apply();
        Listener listener = new Listener();
        SettingsScreenController controller = new SettingsScreenController(activity, preferences,
                0xff212121, 0xff2a2a2a, 0xff303030, 0xff424242,
                0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, "No model connected", listener);

        View screen = controller.show();
        EditText preferredName = findField(screen, "How the assistant should address you");
        preferredName.setText("Sir");
        Switch appearance = findSwitch(screen, "Light appearance");
        assertTrue(appearance != null);
        appearance.performClick();
        assertTrue(appearance.isChecked());
        findText(screen, "Save changes").performClick();

        assertTrue(listener.saved);
        assertTrue(listener.themeChanged);
        assertEquals("Sir", preferences.getString("preferred_name", ""));
        assertTrue(preferences.getBoolean("light_theme", false));
    }


    private Switch findSwitch(View view, String title) {
        if (view instanceof Switch && title.equals(((Switch) view).getContentDescription().toString())) {
            return (Switch) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                Switch result = findSwitch(group.getChildAt(i), title);
                if (result != null) return result;
            }
        }
        return null;
    }

    private TextView findText(View view, String text) {
        if (view instanceof TextView && text.equals(((TextView) view).getText().toString())) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView result = findText(group.getChildAt(i), text);
                if (result != null) return result;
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
                EditText result = findField(group.getChildAt(i), hint);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static final class Listener implements SettingsScreenController.Listener {
        boolean saved;
        boolean themeChanged;
        @Override public void onBack() {}
        @Override public void onOpenProviders() {}
        @Override public void onOpenMemory() {}
        @Override public void onSaved(boolean changed) { saved = true; themeChanged = changed; }
    }
}
