package com.personalai.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import com.personalai.app.ui.conversations.ConversationsScreen;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w320dp-h480dp")
public final class ConversationsScreenTest {
    @Test public void narrowScreenKeepsHeaderAndSearchWithinViewport() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ConversationsScreen screen = screen(activity, new ArrayList<>(), new CapturingListener());
        View root = screen.view();
        assertNotNull(findText(root, "Chats"));
        assertNotNull(findText(root, "New chat"));
        assertNotNull(findField(root, "Search conversations"));
        assertTrue(root.getLayoutParams() == null || root.getLayoutParams().width != 0);
    }

    @Test public void pinnedFilterShowsOnlyPinnedConversations() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        List<AppDb.Conversation> values = new ArrayList<>();
        AppDb.Conversation pinned = conversation("pinned", "Pinned chat", true);
        AppDb.Conversation ordinary = conversation("ordinary", "Ordinary chat", false);
        values.add(pinned);
        values.add(ordinary);
        CapturingListener listener = new CapturingListener();
        ConversationsScreen screen = screen(activity, values, listener);

        findText(screen.view(), "Pinned").performClick();

        assertEquals("Pinned", listener.filter);
        assertNotNull(findText(screen.view(), "★  Pinned chat"));
        assertEquals(null, findText(screen.view(), "Ordinary chat"));
    }

    @Test public void selectingConversationCallsHost() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        List<AppDb.Conversation> values = new ArrayList<>();
        AppDb.Conversation item = conversation("chat-1", "Continue chat", false);
        values.add(item);
        CapturingListener listener = new CapturingListener();
        ConversationsScreen screen = screen(activity, values, listener);

        ((View) findText(screen.view(), "Continue chat").getParent().getParent()).performClick();

        assertEquals("chat-1", listener.selectedId);
    }

    private ConversationsScreen screen(Activity activity, List<AppDb.Conversation> values,
                                        CapturingListener listener) {
        return new ConversationsScreen(activity, 0xff212121, 0xff2a2a2a, 0xff303030,
                0xff424242, 0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, "All", () -> values, listener);
    }

    private AppDb.Conversation conversation(String id, String title, boolean pinned) {
        AppDb.Conversation item = new AppDb.Conversation();
        item.id = id;
        item.title = title;
        item.pinned = pinned;
        return item;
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

    private static final class CapturingListener implements ConversationsScreen.Listener {
        String filter;
        String selectedId;
        @Override public void onBack() {}
        @Override public void onNewChat() {}
        @Override public void onMemory() {}
        @Override public void onSettings() {}
        @Override public void onSearchAllMessages() {}
        @Override public void onFilterChanged(String value) { filter = value; }
        @Override public void onSelectConversation(AppDb.Conversation item) { selectedId = item.id; }
        @Override public void onConversationLongPress(AppDb.Conversation item) {}
    }
}
