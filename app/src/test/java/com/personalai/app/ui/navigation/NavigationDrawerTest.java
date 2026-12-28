package com.personalai.app.ui.navigation;

import android.app.Activity;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.personalai.app.AppDb;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Collections;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public final class NavigationDrawerTest {
    @Test public void emptyRecentListStillShowsEveryPrimaryNavigationDestination() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        NavigationDrawer drawer = new NavigationDrawer(activity,
                Color.rgb(30, 30, 30), Color.rgb(42, 42, 42), Color.rgb(50, 50, 50),
                Color.rgb(70, 70, 70), Color.WHITE, Color.LTGRAY, Color.WHITE,
                Collections.<AppDb.Conversation>emptyList(), null, "Example · model-small",
                new NavigationDrawer.Listener() {
                    @Override public void onNewChat() {}
                    @Override public void onSearch() {}
                    @Override public void onShowConversations() {}
                    @Override public void onSelectConversation(AppDb.Conversation conversation) {}
                    @Override public void onConversationLongPress(AppDb.Conversation conversation) {}
                    @Override public void onMemory() {}
                    @Override public void onProviders() {}
                    @Override public void onSettings() {}
                    @Override public void onClosed() {}
                });

        drawer.show();
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();

        assertTrue(hasText(decor, "New chat"));
        assertTrue(hasText(decor, "Search"));
        assertTrue(hasText(decor, "RECENT CHATS"));
        assertTrue(hasText(decor, "Your chats will appear here"));
        assertTrue(hasText(decor, "Memory"));
        assertTrue(hasText(decor, "Model providers"));
        assertTrue(hasText(decor, "Settings"));
        assertTrue(hasText(decor, "ACTIVE MODEL"));
        assertTrue(hasText(decor, "Example · model-small"));

        drawer.close();
        assertNotNull(activity.getWindow().getDecorView());
    }

    private boolean hasText(View view, String expected) {
        if (view instanceof TextView && expected.contentEquals(((TextView) view).getText())) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasText(group.getChildAt(i), expected)) return true;
            }
        }
        return false;
    }
}
