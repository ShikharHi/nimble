package com.personalai.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import com.personalai.app.ui.memory.MemoryListView;
import com.personalai.app.ui.memory.MemoryScreen;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w320dp-h480dp")
public final class MemoryScreenTest {
    @Test public void memoryScreenRoutesSearchCategoryAndAddActions() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        CapturingListener listener = new CapturingListener();
        MemoryScreen screen = create(activity, listener);

        EditText search = findField(screen.view(), "Search saved memories");
        assertNotNull(search);
        search.setText("school");
        findText(screen.view(), "Projects").performClick();
        findText(screen.view(), "Add memory").performClick();

        assertEquals("school", listener.query);
        assertEquals("Projects", listener.category);
        assertEquals(1, listener.adds);
    }

    @Test public void optionalModelControlReportsHostAction() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        CapturingListener listener = new CapturingListener();
        MemoryScreen screen = create(activity, listener);

        findText(screen.view(), "Download local embedding model · ~23 MB").performClick();
        assertEquals(1, listener.modelActions);
        screen.setEmbeddingModelInstalled(true);
        assertNotNull(findText(screen.view(), "Remove downloaded local model"));
    }

    private MemoryScreen create(Activity activity, CapturingListener listener) {
        MemoryListView list = new MemoryListView(activity, 0xff2a2a2a, 0xff424242,
                0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, 0xffdd8888,
                new MemoryListView.DataSource() {
                    @Override public List<AppDb.Memory> search(String query) { return Collections.emptyList(); }
                    @Override public String conversationTitle(String id) { return ""; }
                }, new MemoryListView.Listener() {
                    @Override public void onTogglePin(AppDb.Memory memory) {}
                    @Override public void onEdit(AppDb.Memory memory) {}
                    @Override public void onDelete(AppDb.Memory memory) {}
                    @Override public void onOpenSource(AppDb.Memory memory) {}
                });
        return new MemoryScreen(activity, 0xff212121, 0xff2a2a2a, 0xff303030,
                0xff424242, 0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, 0xffdd8888,
                true, true, false, false, "Memory is ready.", "All", list, listener);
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

    private static final class CapturingListener implements MemoryScreen.Listener {
        String query;
        String category;
        int adds;
        int modelActions;
        @Override public void onBack() {}
        @Override public void onAddMemory() { adds++; }
        @Override public void onSearchChanged(String value) { query = value; }
        @Override public void onCategoryChanged(String value) { category = value; }
        @Override public void onMemoryRecallChanged(boolean enabled) {}
        @Override public void onAutomaticSaveChanged(boolean enabled) {}
        @Override public void onSemanticRetrievalChanged(boolean enabled) {}
        @Override public void onEmbeddingModelAction() { modelActions++; }
        @Override public void onExport() {}
        @Override public void onImport() {}
        @Override public void onClearAll() {}
    }
}
