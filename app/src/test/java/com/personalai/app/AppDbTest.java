package com.personalai.app;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public final class AppDbTest {
    private Context context;
    private AppDb db;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase("personal_ai.db");
        db = new AppDb(context);
    }

    @After public void tearDown() {
        if (db != null) db.close();
        context.deleteDatabase("personal_ai.db");
    }

    @Test public void conversationMessagesAndTitlePersist() {
        String id = db.createConversation();
        db.addMessage(id, "user", "Plan my study schedule");
        db.addMessage(id, "assistant", "Start with mathematics");

        assertEquals("Plan my study schedule", db.conversations(true).get(0).title);
        assertEquals(2, db.messages(id, 20).size());
        assertEquals("user", db.messages(id, 20).get(0).role);
        assertEquals("assistant", db.messages(id, 20).get(1).role);
    }

    @Test public void replaceLastMessageRollsBackWhenInsertFails() {
        String id = db.createConversation();
        db.addMessage(id, "user", "Keep this message");
        db.addMessage(id, "assistant", "Original assistant response");

        try {
            db.replaceLastMessage(id, "assistant", null);
            fail("Expected NOT NULL constraint failure");
        } catch (RuntimeException expected) {
            // The transaction must restore the row deleted before the failed insert.
        }

        assertEquals(2, db.messages(id, 20).size());
        assertEquals("Original assistant response", db.messages(id, 20).get(1).content);
    }

    @Test public void memoryDeduplicationIsPersisted() {
        db.saveMemory("preference", "Prefers concise answers", "conversation-a");
        db.saveMemory("preference", "prefers concise answers", "conversation-b");
        assertEquals(1, db.memories(null).size());
    }

    @Test public void deletingConversationCascadesToMessages() {
        String id = db.createConversation();
        db.addMessage(id, "user", "Delete this conversation");
        db.deleteConversation(id);
        assertTrue(db.messages(id, 20).isEmpty());
        assertFalse(db.conversations(true).stream().anyMatch(item -> id.equals(item.id)));
    }
}
