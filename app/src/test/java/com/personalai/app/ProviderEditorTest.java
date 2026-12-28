package com.personalai.app;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import com.personalai.app.ui.providers.ProviderEditor;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w320dp-h480dp")
public final class ProviderEditorTest {
    @Test public void editorFillsSmallScreenAndKeepsActionsVisible() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Dialog dialog = editor(activity, provider(), new CapturingListener()).show();

        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, dialog.getWindow().getAttributes().width);
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, dialog.getWindow().getAttributes().height);
        assertNotNull(findText(dialog.getWindow().getDecorView(), "Cancel"));
        assertNotNull(findText(dialog.getWindow().getDecorView(), "Save"));
        assertNotNull(findText(dialog.getWindow().getDecorView(), "Test connection"));
        assertTrue(findText(dialog.getWindow().getDecorView(), "ADVANCED") != null);
        dialog.dismiss();
    }

    @Test public void missingApiUrlShowsInlineErrorWithoutClosingEditor() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ApiConfig config = provider();
        config.baseUrl = "";
        Dialog dialog = editor(activity, config, new CapturingListener()).show();

        findText(dialog.getWindow().getDecorView(), "Save").performClick();

        EditText baseUrl = findField(dialog.getWindow().getDecorView(), "For example, https://host/v1");
        assertNotNull(baseUrl);
        assertEquals("Enter an API base URL.", baseUrl.getError().toString());
        assertTrue(dialog.isShowing());
        dialog.dismiss();
    }

    @Test public void savingAnEditedProviderRetainsItsStoredToken() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        CapturingListener listener = new CapturingListener();
        Dialog dialog = editor(activity, provider(), listener).show();

        findText(dialog.getWindow().getDecorView(), "Save").performClick();

        assertNotNull(listener.saved);
        assertEquals("existing-token", listener.saved.token);
        assertEquals("https://api.example.com/v1", listener.saved.baseUrl);
        assertFalse(dialog.isShowing());
    }

    private ProviderEditor editor(Activity activity, ApiConfig config, CapturingListener listener) {
        return new ProviderEditor(activity, config, false, 0xff212121, 0xff303030, 0xff424242,
                0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, listener);
    }

    private ApiConfig provider() {
        ApiConfig config = new ApiConfig();
        config.id = "provider-1";
        config.name = "Example";
        config.baseUrl = "https://api.example.com/v1";
        config.model = "chat-model";
        config.token = "existing-token";
        config.headers = "";
        config.systemPrompt = "";
        return config;
    }

    private TextView findText(View view, String value) {
        if (view instanceof TextView && value.equals(((TextView) view).getText().toString())) {
            return (TextView) view;
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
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
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                EditText found = findField(group.getChildAt(i), hint);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static final class CapturingListener implements ProviderEditor.Listener {
        ApiConfig saved;

        @Override public void onSave(ApiConfig config) {
            saved = config;
        }

        @Override public void onTest(ApiConfig config) {}
    }
}
