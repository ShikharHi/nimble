package com.personalai.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;

import com.personalai.app.chat.ChatSessionController;
import com.personalai.app.data.preferences.AppPreferences;
import com.personalai.app.data.repositories.ProviderRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.concurrent.Executor;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w360dp-h740dp")
public final class ChatSessionControllerTest {
    private AppDb database;
    private LocalEmbeddingEngine embeddings;
    private ChatSessionController session;

    @Before public void setUp() {
        RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db");
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        database = new AppDb(RuntimeEnvironment.getApplication());
        embeddings = new LocalEmbeddingEngine(RuntimeEnvironment.getApplication());
        AppPreferences preferences = new AppPreferences(RuntimeEnvironment.getApplication());
        preferences.shared().edit().clear().apply();
        ProviderRepository providers = new ProviderRepository(database,
                new SecretStore(RuntimeEnvironment.getApplication()), preferences);
        Executor direct = Runnable::run;
        session = new ChatSessionController(activity, database, providers,
                new OpenAiClient(), embeddings, preferences, direct,
                0xff212121, 0xff303030, 0xff424242, 0xff303030,
                0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, null,
                new ChatSessionController.Listener() {
                    @Override public String activeConversationId() { return database.createConversation(); }
                    @Override public void onOpenNavigation() {}
                    @Override public void onOpenProviders() {}
                    @Override public void onToast(String message) {}
                    @Override public void onSemanticMemorySuggestion(String userMessage) {}
                    @Override public void onQueueMemoryExtraction(ApiConfig config, String conversationId) {}
                });
    }

    @After public void tearDown() {
        if (session != null) session.close();
        if (embeddings != null) embeddings.close();
        if (database != null) database.close();
        RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db");
    }

    @Test public void updateThemeAppliesNewPaletteToNextChatScreen() {
        View dark = session.build("chat-dark");
        assertEquals(0xff212121, ((ColorDrawable) dark.getBackground()).getColor());

        session.updateTheme(0xffffffff, 0xfff4f4f5, 0xffe2e2e4, 0xfff4f4f5,
                Color.BLACK, 0xff696969, 0xff191919, null);
        View light = session.build("chat-light");

        assertEquals(Color.WHITE, ((ColorDrawable) light.getBackground()).getColor());
    }
}
