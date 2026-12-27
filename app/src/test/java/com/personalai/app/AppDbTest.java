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

    @Test public void editingAnOlderUserMessageRemovesOnlyLaterTurns() {
        String id = db.createConversation();
        db.addMessage(id, "user", "Original first question");
        db.addMessage(id, "assistant", "First answer");
        db.addMessage(id, "user", "Second question");
        db.addMessage(id, "assistant", "Second answer");
        db.setSummary(id, "Summary that is now stale");
        long selectedId = db.messages(id, 20).get(0).id;

        assertTrue(db.editUserMessageAndDeleteFollowing(id, selectedId, "Corrected first question"));

        assertEquals(1, db.messages(id, 20).size());
        assertEquals("Corrected first question", db.messages(id, 20).get(0).content);
        assertEquals("Corrected first question", db.conversations(true).get(0).title);
        assertEquals("", db.summary(id));
    }

    @Test public void regeneratingAnOlderAssistantMessageRemovesFollowingTurns() {
        String id = db.createConversation();
        db.addMessage(id, "user", "First question");
        long responseId = db.addMessage(id, "assistant", "First answer");
        db.addMessage(id, "user", "Second question");
        db.addMessage(id, "assistant", "Second answer");

        assertTrue(db.removeAssistantMessageAndFollowing(id, responseId));

        assertEquals(1, db.messages(id, 20).size());
        assertEquals("First question", db.messages(id, 20).get(0).content);
    }

    @Test public void archivedConversationsCanBeRestored() {
        String id = db.createConversation();
        db.archive(id);
        assertTrue(db.conversations(false).isEmpty());

        db.unarchive(id);

        assertEquals(1, db.conversations(false).size());
        assertEquals(id, db.conversations(false).get(0).id);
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

    @Test public void memoryRetrievalUsesWholeTokensAndRanksMatches() {
        db.saveMemory("Projects", "Builds Android applications", "conversation-a");
        db.saveMemory("Education", "Studies physics and mathematics", "conversation-b");
        db.saveMemory("Preferences", "Prefers concise answers", "conversation-c");

        String relevant = db.relevantMemories("I am studying physics");

        assertTrue(relevant.contains("Studies physics and mathematics"));
        assertFalse(relevant.contains("Builds Android applications"));
        assertFalse(relevant.contains("Prefers concise answers"));
    }

    @Test public void savingMemoryRejectsPartialOverlapButSkipsNearDuplicates() {
        assertTrue(db.saveMemory("Personal", "Lives in India", "conversation-a"));
        assertTrue(db.saveMemory("Education", "Lives in India and studies computer science", "conversation-b"));
        assertFalse(db.saveMemory("Personal", "Lives in India", "conversation-c"));
        assertEquals(2, db.memories(null).size());
    }

    @Test public void memoryLengthIsBounded() {
        StringBuilder longFact = new StringBuilder();
        for (int i = 0; i < 700; i++) longFact.append('x');
        assertTrue(db.saveMemory("Personal", longFact.toString(), "conversation-a"));
        assertEquals(500, db.memories(null).get(0).content.length());
    }
}
