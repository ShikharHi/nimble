package com.personalai.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.personalai.app.ui.chat.MessageAdapter;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w320dp-h480dp")
public final class MessageAdapterTest {
    @Test public void emptyConversationShowsSuggestionsThatPopulateComposer() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        LinearLayout container = new LinearLayout(activity);
        EditText composer = new EditText(activity);
        MessageAdapter adapter = adapter(activity, container, composer, new CapturingListener());

        adapter.render(Collections.emptyList());

        assertNotNull(findText(container, "What can I help with?"));
        View card = (View) findText(container, "Learn something").getParent();
        card.performClick();
        assertEquals("Learn something: ", composer.getText().toString());
    }

    @Test public void assistantMessageActionsAreDelegated() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        LinearLayout container = new LinearLayout(activity);
        EditText composer = new EditText(activity);
        CapturingListener listener = new CapturingListener();
        MessageAdapter adapter = adapter(activity, container, composer, listener);
        ChatMessage message = new ChatMessage("assistant", "A helpful response");
        message.id = 12;

        adapter.render(Arrays.asList(message));
        assertNotNull(findText(container, "A helpful response"));
        assertNotNull(adapter.rowForMessage(12L));
        findText(container, "Copy").performClick();
        findText(container, "Regenerate").performClick();

        assertEquals("A helpful response", listener.copied);
        assertEquals(12L, listener.regenerated);
    }

    private MessageAdapter adapter(Activity activity, LinearLayout container, EditText composer,
                                   CapturingListener listener) {
        return new MessageAdapter(activity, container, composer, null, 0xff212121, 0xff303030,
                0xff303030, 0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, listener);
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

    private static final class CapturingListener implements MessageAdapter.Listener {
        String copied;
        long regenerated;
        @Override public void onCopy(String content) { copied = content; }
        @Override public void onRegenerate(long id) { regenerated = id; }
        @Override public void onEditUserMessage(String content, long id) {}
    }
}
