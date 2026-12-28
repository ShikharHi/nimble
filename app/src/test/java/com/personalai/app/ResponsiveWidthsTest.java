package com.personalai.app;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.personalai.app.ui.chat.ChatScreen;
import com.personalai.app.ui.conversations.ConversationsScreen;
import com.personalai.app.ui.memory.MemoryListView;
import com.personalai.app.ui.memory.MemoryScreen;
import com.personalai.app.ui.providers.ProvidersScreen;
import com.personalai.app.ui.settings.SettingsScreen;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Collections;
import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public final class ResponsiveWidthsTest {
    @Test
    @Config(sdk = 28, qualifiers = "w360dp-h740dp")
    public void chatAndConversationScreensMeasureAt360dp() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ChatScreen chat = new ChatScreen(activity, 0xff212121, 0xff303030, 0xff424242,
                0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, new ChatScreen.Listener() {
                    @Override public void onOpenNavigation() {}
                    @Override public void onSendOrStop() {}
                });
        assertFits(activity, chat.view(), "chat-360dp");
        assertTrue(chat.sendButton().getMeasuredWidth() > 0);

        ConversationsScreen conversations = new ConversationsScreen(activity,
                0xff212121, 0xff2a2a2a, 0xff303030, 0xff424242,
                0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, "All", Collections::emptyList,
                new ConversationsScreen.Listener() {
                    @Override public void onBack() {}
                    @Override public void onNewChat() {}
                    @Override public void onMemory() {}
                    @Override public void onSettings() {}
                    @Override public void onSearchAllMessages() {}
                    @Override public void onFilterChanged(String filter) {}
                    @Override public void onSelectConversation(AppDb.Conversation item) {}
                    @Override public void onConversationLongPress(AppDb.Conversation item) {}
                });
        assertFits(activity, conversations.view(), "conversations-360dp");
    }

    @Test
    @Config(sdk = 28, qualifiers = "w393dp-h873dp")
    public void settingsAndProvidersScreensMeasureAt393dp() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SettingsScreen.Values values = new SettingsScreen.Values();
        values.assistantName = "Personal AI";
        values.personality = "Helpful and honest.";
        SettingsScreen settings = new SettingsScreen(activity, 0xff212121, 0xff2a2a2a,
                0xff303030, 0xff424242, 0xffeeeeee, 0xffaaaaaa, 0xffeeeeee,
                values, "No provider", new SettingsScreen.Listener() {
                    @Override public void onBack() {}
                    @Override public void onOpenProviders() {}
                    @Override public void onOpenMemory() {}
                    @Override public void onSave(SettingsScreen.Values values) {}
                });
        assertFits(activity, settings.view(), "settings-393dp");

        ProvidersScreen providers = new ProvidersScreen(activity, 0xff212121, 0xff2a2a2a,
                0xff424242, 0xffeeeeee, 0xffaaaaaa, 0xffeeeeee,
                Collections.emptyList(), "", new ProvidersScreen.Listener() {
                    @Override public void onBack() {}
                    @Override public void onAddProvider() {}
                    @Override public void onUseProvider(ApiConfig config) {}
                    @Override public void onEditProvider(ApiConfig config) {}
                    @Override public void onMore(ApiConfig config) {}
                });
        assertFits(activity, providers.view(), "providers-393dp");
    }

    @Test
    @Config(sdk = 28, qualifiers = "w412dp-h915dp")
    public void memoryScreenMeasuresAt412dp() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        MemoryListView list = new MemoryListView(activity, 0xff2a2a2a, 0xff424242,
                0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, 0xffdd8888,
                new MemoryListView.DataSource() {
                    @Override public java.util.List<AppDb.Memory> search(String query) {
                        return Collections.emptyList();
                    }
                    @Override public String conversationTitle(String id) { return ""; }
                }, new MemoryListView.Listener() {
                    @Override public void onTogglePin(AppDb.Memory memory) {}
                    @Override public void onEdit(AppDb.Memory memory) {}
                    @Override public void onDelete(AppDb.Memory memory) {}
                    @Override public void onOpenSource(AppDb.Memory memory) {}
                });
        MemoryScreen screen = new MemoryScreen(activity, 0xff212121, 0xff2a2a2a,
                0xff303030, 0xff424242, 0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, 0xffdd8888,
                true, true, false, false, "Memory is ready.", "All", list,
                new MemoryScreen.Listener() {
                    @Override public void onBack() {}
                    @Override public void onAddMemory() {}
                    @Override public void onSearchChanged(String query) {}
                    @Override public void onCategoryChanged(String category) {}
                    @Override public void onMemoryRecallChanged(boolean enabled) {}
                    @Override public void onAutomaticSaveChanged(boolean enabled) {}
                    @Override public void onSemanticRetrievalChanged(boolean enabled) {}
                    @Override public void onEmbeddingModelAction() {}
                    @Override public void onExport() {}
                    @Override public void onImport() {}
                    @Override public void onClearAll() {}
                });
        assertFits(activity, screen.view(), "memory-412dp");
    }

    private void assertFits(Activity activity, View view, String screenshotName) throws Exception {
        int width = activity.getResources().getDisplayMetrics().widthPixels;
        int height = activity.getResources().getDisplayMetrics().heightPixels;
        activity.setContentView(view);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, width, height);
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
        assertTrue(view.getMeasuredWidth() <= width);
        assertDescendantsFit(view, width);
        captureScreenshot(decor, screenshotName);
    }

    private void assertDescendantsFit(View view, int maxWidth) {
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            assertTrue(child.getMeasuredWidth() <= maxWidth);
            assertDescendantsFit(child, maxWidth);
        }
    }

    private void captureScreenshot(View view, String name) throws Exception {
        int width = Math.max(1, view.getMeasuredWidth());
        int height = Math.max(1, view.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));

        File working = new File(System.getProperty("user.dir"));
        File appDirectory = new File(working, "app");
        if (!new File(appDirectory, "build.gradle").isFile()) appDirectory = working;
        File outputDirectory = new File(appDirectory, "build/reports/ui-snapshots");
        if (!outputDirectory.exists() && !outputDirectory.mkdirs()) {
            throw new IllegalStateException("Could not create UI screenshot directory.");
        }
        File output = new File(outputDirectory, name + ".png");
        try (FileOutputStream stream = new FileOutputStream(output)) {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                throw new IllegalStateException("Could not write UI screenshot.");
            }
        } finally {
            bitmap.recycle();
        }
    }
}
