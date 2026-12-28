package com.personalai.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.personalai.app.ui.navigation.NavigationDrawer;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w320dp-h480dp")
public final class NavigationDrawerTest {
    @Test public void drawerFitsNarrowPhoneAndCanBeDismissed() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        CapturingListener listener = new CapturingListener();
        int originalChildren = ((ViewGroup) activity.getWindow().getDecorView()).getChildCount();
        NavigationDrawer drawer = createDrawer(activity, listener).show();

        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        FrameLayout overlay = (FrameLayout) decor.getChildAt(decor.getChildCount() - 1);
        assertNotNull(overlay);
        View drawerPanel = overlay.getChildAt(1);
        assertNotNull(drawerPanel);
        int width = ((FrameLayout.LayoutParams) drawerPanel.getLayoutParams()).width;
        assertTrue(width > 0);
        assertTrue(width < activity.getResources().getDisplayMetrics().widthPixels);

        overlay.getChildAt(0).performClick();
        assertEquals(1, listener.closed);
        assertEquals(originalChildren, decor.getChildCount());
        drawer.close();
    }

    @Test public void newChatActionDismissesDrawerBeforeCallingHost() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        CapturingListener listener = new CapturingListener();
        createDrawer(activity, listener).show();

        TextView newChat = findText((ViewGroup) activity.getWindow().getDecorView(), "New chat");
        assertNotNull(newChat);
        ((View) newChat.getParent()).performClick();

        assertEquals(1, listener.newChats);
        assertEquals(1, listener.closed);
    }

    private NavigationDrawer createDrawer(Activity activity, CapturingListener listener) {
        return new NavigationDrawer(activity, 0xff212121, 0xff2a2a2a, 0xff303030,
                0xff424242, 0xffeeeeee, 0xffaaaaaa, 0xffeeeeee,
                Collections.emptyList(), "", listener);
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

    private static final class CapturingListener implements NavigationDrawer.Listener {
        int newChats;
        int closed;
        @Override public void onNewChat() { newChats++; }
        @Override public void onSearch() {}
        @Override public void onShowConversations() {}
        @Override public void onSelectConversation(AppDb.Conversation conversation) {}
        @Override public void onConversationLongPress(AppDb.Conversation conversation) {}
        @Override public void onMemory() {}
        @Override public void onProviders() {}
        @Override public void onSettings() {}
        @Override public void onClosed() { closed++; }
    }
}
