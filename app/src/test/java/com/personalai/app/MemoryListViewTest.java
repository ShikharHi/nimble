package com.personalai.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.personalai.app.ui.memory.MemoryListView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w320dp-h480dp")
public final class MemoryListViewTest {
    @Test public void emptyMemoryStateIsReadable() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        MemoryListView list = create(activity, new ArrayList<>(), new CapturingListener());
        list.refresh("", "All");
        assertNotNull(findText(list.view(), "No saved memories yet. Useful facts can be extracted after chats, or added manually."));
    }

    @Test public void categoryFilterAndPinActionAreDelegated() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        List<AppDb.Memory> values = new ArrayList<>();
        AppDb.Memory personal = memory(1, "Personal", "Lives in Vadodara");
        AppDb.Memory project = memory(2, "Projects", "Builds Personal AI");
        values.add(personal);
        values.add(project);
        CapturingListener listener = new CapturingListener();
        MemoryListView list = create(activity, values, listener);
        list.refresh("", "Personal");

        assertNotNull(findText(list.view(), "Lives in Vadodara"));
        assertNull(findText(list.view(), "Builds Personal AI"));
        findText(list.view(), "Pin").performClick();
        assertEquals(1L, listener.pinnedId);
    }

    private MemoryListView create(Activity activity, List<AppDb.Memory> values, CapturingListener listener) {
        return new MemoryListView(activity, 0xff2a2a2a, 0xff424242, 0xffeeeeee,
                0xffaaaaaa, 0xffeeeeee, 0xffdd8888, new MemoryListView.DataSource() {
                    @Override public List<AppDb.Memory> search(String query) { return values; }
                    @Override public String conversationTitle(String id) { return "Source chat"; }
                }, listener);
    }

    private AppDb.Memory memory(long id, String category, String content) {
        AppDb.Memory memory = new AppDb.Memory();
        memory.id = id;
        memory.category = category;
        memory.content = content;
        return memory;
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

    private static final class CapturingListener implements MemoryListView.Listener {
        long pinnedId;
        @Override public void onTogglePin(AppDb.Memory memory) { pinnedId = memory.id; }
        @Override public void onEdit(AppDb.Memory memory) {}
        @Override public void onDelete(AppDb.Memory memory) {}
        @Override public void onOpenSource(AppDb.Memory memory) {}
    }
}
