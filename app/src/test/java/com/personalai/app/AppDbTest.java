package com.personalai.app;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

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

    @Test public void semanticRetrievalFindsRelatedMemoryWithoutKeywordOverlap() {
        db.saveMemory("Personal", "Lives in India", "conversation-a");
        db.saveMemory("Projects", "Building an Android application", "conversation-b");
        db.setMemoryEmbedding(db.findMemoryId("Lives in India", "conversation-a"), new float[]{1f, 0f, 0f});
        db.setMemoryEmbedding(db.findMemoryId("Building an Android application", "conversation-b"), new float[]{0f, 1f, 0f});

        String retrieved = db.relevantMemories("Where is my home?", new float[]{0.99f, 0.01f, 0f});

        assertTrue(retrieved.contains("Lives in India"));
        assertFalse(retrieved.contains("Building an Android application"));
    }

    @Test public void updatingMemoryClearsStaleEmbedding() {
        db.saveMemory("Personal", "Lives in India", "conversation-a");
        AppDb.Memory memory = db.memories(null).get(0);
        db.setMemoryEmbedding(memory.id, new float[]{1f, 0f});
        db.updateMemory(memory.id, "Personal", "Lives in another country");
        assertTrue(db.memories(null).get(0).embedding == null);
    }

    @Test public void versionOneDatabaseMigratesMemoryEmbeddingColumn() {
        db.close();
        android.database.sqlite.SQLiteDatabase legacy = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(
                context.getDatabasePath("personal_ai.db"), null);
        legacy.execSQL("CREATE TABLE memories (id INTEGER PRIMARY KEY AUTOINCREMENT, category TEXT NOT NULL, content TEXT NOT NULL, source_id TEXT NOT NULL DEFAULT '', pinned INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL)");
        legacy.execSQL("CREATE TABLE conversations (id TEXT PRIMARY KEY, title TEXT NOT NULL, summary TEXT NOT NULL DEFAULT '', pinned INTEGER NOT NULL DEFAULT 0, archived INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL)");
        legacy.setVersion(1);
        legacy.close();

        db = new AppDb(context);
        try (android.database.Cursor cursor = db.getReadableDatabase().rawQuery("PRAGMA table_info(memories)", null)) {
            boolean found = false;
            while (cursor.moveToNext()) if ("embedding".equals(cursor.getString(1))) found = true;
            assertTrue(found);
        }
        try (android.database.Cursor cursor = db.getReadableDatabase().rawQuery("PRAGMA table_info(conversations)", null)) {
            boolean found = false;
            while (cursor.moveToNext()) if ("embedding".equals(cursor.getString(1))) found = true;
            assertTrue(found);
        }
    }

    @Test public void semanticEpisodicRecallFindsPastConversationSummary() {
        String past = db.createConversation();
        db.setSummary(past, "The user decided to build a private Android AI companion for personal projects.");
        db.setConversationEmbedding(past, new float[]{1f, 0f, 0f});

        String retrieved = db.relevantConversationSummaries(
                "Tell me about my mobile assistant idea", new float[]{0.98f, 0.02f, 0f});

        assertTrue(retrieved.contains("private Android AI companion"));
    }

    @Test public void globalMessageRecallExcludesTheCurrentConversation() {
        String past = db.createConversation();
        db.addMessage(past, "user", "I am building a local Android application with semantic search.");
        String current = db.createConversation();
        db.addMessage(current, "user", "What did I tell you earlier?");

        String retrieved = db.searchMessagesAcrossConversations("Android semantic search", current, 3);

        assertTrue(retrieved.contains("local Android application"));
        assertFalse(retrieved.contains("What did I tell you earlier"));
    }

    @Test public void staleExtractionCannotOverwriteANewerConversationSummary() {
        String id = db.createConversation();
        db.addMessage(id, "user", "First discussion");
        long firstMessage = db.latestMessageId(id);
        assertTrue(db.setSummaryIfLatest(id, "Summary from first discussion", firstMessage));
        db.addMessage(id, "user", "Newer discussion");

        assertFalse(db.setSummaryIfLatest(id, "Stale summary", firstMessage));
        assertEquals("Summary from first discussion", db.summary(id));
    }

    @Test public void updatingSummaryClearsItsOldSemanticVector() {
        String id = db.createConversation();
        db.setSummary(id, "Original summary");
        db.setConversationEmbedding(id, new float[]{1f, 0f});
        db.setSummary(id, "Updated summary");
        assertEquals(1, db.conversationSummariesMissingEmbeddings().size());
    }

    @Test public void clearAllMemoryRemovesFactsAndSummariesButKeepsChatMessages() {
        String id = db.createConversation();
        db.addMessage(id, "user", "Keep this chat history");
        db.setSummary(id, "Old episodic summary");
        db.saveMemory("Personal", "Lives in India", id);

        db.clearAllMemory();

        assertTrue(db.memories(null).isEmpty());
        assertEquals("", db.summary(id));
        assertEquals(1, db.messages(id, 10).size());
        assertTrue(db.conversationSummariesMissingEmbeddings().isEmpty());
    }

    @Test public void staleMemoryEmbeddingCannotOverwriteAnEditedFact() {
        db.saveMemory("Personal", "Lives in India", "conversation-a");
        long id = db.findMemoryId("Lives in India", "conversation-a");
        db.updateMemory(id, "Personal", "Lives in another country");

        assertFalse(db.setMemoryEmbeddingForContent(id, "Lives in India", new float[]{1f, 0f}));
        assertTrue(db.memories(null).get(0).embedding == null);
    }

    @Test public void staleSummaryEmbeddingCannotOverwriteANewerSummary() {
        String id = db.createConversation();
        db.setSummary(id, "Old summary");
        db.setSummary(id, "New summary");

        assertFalse(db.setConversationEmbeddingForSummary(id, "Old summary", new float[]{1f, 0f}));
        assertTrue(db.conversationSummariesMissingEmbeddings().size() == 1);
    }
    @Test public void messageSearchReturnsConversationAndMessageIds() {
        String conversationId = db.createConversation();
        db.addMessage(conversationId, "user", "A question about Android layout");
        long targetId = db.addMessage(conversationId, "assistant", "Use compact responsive spacing.");
        db.addMessage(conversationId, "user", "Thanks");

        List<AppDb.SearchResult> results = db.searchMessageResults("responsive spacing");

        assertEquals(1, results.size());
        assertEquals(conversationId, results.get(0).conversationId);
        assertEquals(targetId, results.get(0).messageId);
        assertEquals("assistant", results.get(0).role);
        assertTrue(results.get(0).content.contains("compact responsive spacing"));
    }

    @Test public void openingSearchResultLoadsNearbyConversationTurns() {
        String conversationId = db.createConversation();
        db.addMessage(conversationId, "user", "first");
        db.addMessage(conversationId, "assistant", "second");
        long targetId = db.addMessage(conversationId, "user", "third");
        db.addMessage(conversationId, "assistant", "fourth");
        db.addMessage(conversationId, "user", "fifth");

        List<ChatMessage> window = db.messagesAroundMessage(conversationId, targetId, 1, 1);

        assertEquals(3, window.size());
        assertEquals("second", window.get(0).content);
        assertEquals("third", window.get(1).content);
        assertEquals("fourth", window.get(2).content);
    }


    @Test public void agentMemoriesUseTheSameDatabaseButStayScopedByAgent() {
        long id = db.saveAgentMemory("researcher", "Projects", "Nimble agent runtime is Kotlin-native.");

        assertTrue(id > 0);
        assertEquals(1, db.searchAgentMemories("Kotlin", "researcher", 8).size());
        assertTrue(db.searchAgentMemories("Kotlin", "coder", 8).isEmpty());
        assertTrue(db.memories(null).stream().anyMatch(memory -> memory.id == id));
    }

    @Test public void versionThreeDatabaseAddsAgentMemoryScopeWithoutLosingFacts() {
        db.close();
        context.deleteDatabase("personal_ai.db");
        android.database.sqlite.SQLiteDatabase legacy = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(
                context.getDatabasePath("personal_ai.db"), null);
        legacy.execSQL("CREATE TABLE memories (id INTEGER PRIMARY KEY AUTOINCREMENT, category TEXT NOT NULL, content TEXT NOT NULL, source_id TEXT NOT NULL DEFAULT '', pinned INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL, embedding BLOB)");
        legacy.execSQL("CREATE TABLE conversations (id TEXT PRIMARY KEY, title TEXT NOT NULL, summary TEXT NOT NULL DEFAULT '', pinned INTEGER NOT NULL DEFAULT 0, archived INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL, embedding BLOB)");
        legacy.execSQL("INSERT INTO memories(category,content,source_id,updated_at) VALUES('Personal','Existing saved fact','legacy',1)");
        legacy.setVersion(3);
        legacy.close();

        db = new AppDb(context);

        assertEquals(1, db.searchAgentMemories("Existing saved fact", "default", 8).size());
        assertEquals("Existing saved fact", db.memories(null).get(0).content);
    }


    @Test public void agentRuntimeCanReadExistingConversationHistory() {
        String conversationId = db.createConversation();
        db.addMessage(conversationId, "user", "First turn");
        db.addMessage(conversationId, "assistant", "First answer");

        List<String> rolesAndMessages = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, String> message : db.recentConversationMessages(conversationId, 24)) {
            rolesAndMessages.add(message.getKey() + ":" + message.getValue());
        }

        assertEquals(2, rolesAndMessages.size());
        assertEquals("user:First turn", rolesAndMessages.get(0));
        assertEquals("assistant:First answer", rolesAndMessages.get(1));
    }

    @Test public void agentContextUsesItsScopedFactsAndPastConversationSummaries() {
        String past = db.createConversation();
        db.setSummary(past, "The user is building Nimble, a Kotlin-native Android AI agent.");
        db.saveAgentMemory("researcher", "Projects", "Nimble is the user's Android agent project.");

        String context = db.buildAgentContext("Tell me about the Nimble Android agent", "researcher",
                db.createConversation(), null);

        assertTrue(context.contains("Nimble is the user's Android agent project"));
        assertTrue(context.contains("Kotlin-native Android AI agent"));
        assertFalse(db.buildAgentContext("Tell me about Nimble", "coder", db.createConversation(), null)
                .contains("user's Android agent project"));
    }

}
