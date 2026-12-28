package com.personalai.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.personalai.app.ui.conversations.ConversationScreenController;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w320dp-h480dp")
public final class ConversationScreenControllerTest {
    private AppDb database;
    private String selectedId;

    @Before public void setUp() {
        RuntimeEnvironmentBridge.resetDatabase();
        database = new AppDb(RuntimeEnvironmentBridge.context());
    }

    @After public void tearDown() {
        if (database != null) database.close();
        RuntimeEnvironmentBridge.resetDatabase();
    }

    @Test public void controllerRoutesConversationSelectionAndFilterChanges() {
        String id = database.createConversation();
        database.addMessage(id, "user", "Continue me");
        CapturingListener listener = new CapturingListener();
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ConversationScreenController controller = controller(activity, listener);

        View screen = controller.show(id, "All");
        View title = findText(screen, "Continue me");
        ((View) title.getParent().getParent()).performClick();

        assertEquals(id, listener.selectedId);

        screen = controller.show(id, "All");
        findText(screen, "Pinned").performClick();
        assertEquals("Pinned", listener.filter);
    }

    private ConversationScreenController controller(Activity activity, CapturingListener listener) {
        return new ConversationScreenController(activity, database, 0xff212121, 0xff2a2a2a,
                0xff303030, 0xff424242, 0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, listener);
    }

    private TextView findText(View view, String expected) {
        if (view instanceof TextView && expected.equals(((TextView) view).getText().toString())) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView result = findText(group.getChildAt(i), expected);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static final class CapturingListener implements ConversationScreenController.Listener {
        String selectedId;
        String filter;
        @Override public void onBack() {}
        @Override public void onNewChat() {}
        @Override public void onMemory() {}
        @Override public void onSettings() {}
        @Override public void onSelectConversation(String id) { selectedId = id; }
        @Override public void onFilterChanged(String value) { filter = value; }
        @Override public void onSearchResult(String id, long messageId) {}
        @Override public void onCancelGeneration(String id) {}
        @Override public void onCurrentConversationRemoved() {}
        @Override public void onToast(String message) {}
    }

    private static final class RuntimeEnvironmentBridge {
        static android.content.Context context() {
            return org.robolectric.RuntimeEnvironment.getApplication();
        }
        static void resetDatabase() {
            context().deleteDatabase("personal_ai.db");
        }
    }
}
