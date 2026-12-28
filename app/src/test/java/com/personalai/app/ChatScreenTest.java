package com.personalai.app;

import android.app.Activity;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;

import com.personalai.app.ui.chat.ChatScreen;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w320dp-h480dp")
public final class ChatScreenTest {
    @Test public void compactChatLayoutProvidesComposerAndMessageViewport() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ChatScreen screen = new ChatScreen(activity, 0xff212121, 0xff303030, 0xff424242,
                0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, new Listener());

        assertNotNull(screen.messageContainer());
        assertNotNull(screen.messageScroll());
        assertNotNull(screen.composer());
        assertEquals(TextUtils.TruncateAt.END, screen.titleView().getEllipsize());
        assertTrue(screen.composer().getMaxLines() > 1);
    }

    @Test public void sendButtonDelegatesToHost() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Listener listener = new Listener();
        ChatScreen screen = new ChatScreen(activity, 0xff212121, 0xff303030, 0xff424242,
                0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, listener);

        screen.sendButton().performClick();

        assertEquals(1, listener.sends);
    }

    private static final class Listener implements ChatScreen.Listener {
        int sends;
        @Override public void onOpenNavigation() {}
        @Override public void onSendOrStop() { sends++; }
    }
}
