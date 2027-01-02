package com.personalai.app

import android.content.Context
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AppDbTest {
    private lateinit var context: Context
    private lateinit var db: AppDb
    @Before fun setUp() { context=RuntimeEnvironment.getApplication(); context.deleteDatabase("personal_ai.db"); db=AppDb(context) }
    @After fun tearDown() { if (::db.isInitialized) db.close(); context.deleteDatabase("personal_ai.db") }

    @Test fun conversationMessagesAndTitlePersist() {
        val id=db.createConversation(); db.addMessage(id,"user","Plan my study schedule"); db.addMessage(id,"assistant","Start with mathematics")
        assertEquals("Plan my study schedule",db.conversations(true).first().title)
        assertEquals(listOf("user","assistant"),db.messages(id,20).map{it.role})
    }
    @Test fun assistantArtifactPathsPersistWithTheirMessage() {
        val id = db.createConversation()
        val uiSpec = """{"version":1,"title":"Quick action","components":[{"type":"text","text":"Ready","style":"body"}]}"""
        val messageId = db.addMessage(id, "assistant", "I created the files.", listOf("docs/plan.md", "src/Main.kt"), uiSpec)

        val loaded = db.messages(id, 20).single()
        assertEquals(messageId, loaded.id)
        assertEquals(listOf("docs/plan.md", "src/Main.kt"), loaded.artifactPaths)
        assertEquals(uiSpec, loaded.inlineUiSpec)
        assertEquals(listOf("docs/plan.md", "src/Main.kt"), db.messagesAroundMessage(id, messageId, 0, 0).single().artifactPaths)
    }
    @Test fun replaceLastMessageReplacesOnlyThePreviousTurn() {
        val id=db.createConversation(); db.addMessage(id,"user","Question"); db.addMessage(id,"assistant","Old answer")
        db.replaceLastMessage(id,"assistant","New answer")
        assertEquals(2,db.messages(id,20).size)
        assertEquals("New answer",db.messages(id,20).last().content)
    }
    @Test fun editingOlderUserMessageRemovesOnlyLaterTurns() {
        val id=db.createConversation(); db.addMessage(id,"user","Original"); db.addMessage(id,"assistant","Answer"); db.addMessage(id,"user","Next")
        val selected=db.messages(id,20).first().id
        assertTrue(db.editUserMessageAndDeleteFollowing(id,selected,"Corrected"))
        assertEquals(listOf("Corrected"),db.messages(id,20).map{it.content}); assertEquals("",db.summary(id))
    }
    @Test fun regeneratingAssistantRemovesFollowingTurns() {
        val id=db.createConversation(); db.addMessage(id,"user","Question"); val answer=db.addMessage(id,"assistant","Answer"); db.addMessage(id,"user","Next")
        assertTrue(db.removeAssistantMessageAndFollowing(id,answer)); assertEquals(1,db.messages(id,20).size)
    }
    @Test fun archivedConversationsCanBeRestored() {
        val id=db.createConversation(); db.archive(id); assertTrue(db.conversations(false).isEmpty()); db.unarchive(id)
        assertEquals(id,db.conversations(false).first().id)
    }
    @Test fun memoryDeduplicationAndRankingWork() {
        db.saveMemory("preference","Prefers concise answers","a"); db.saveMemory("preference","prefers concise answers","b")
        db.saveMemory("Projects","Builds Android applications","c"); db.saveMemory("Education","Studies physics and mathematics","d")
        assertEquals(3,db.memories(null).size)
        val relevant=db.relevantMemories("I am studying physics")
        assertTrue(relevant.contains("Studies physics and mathematics")); assertFalse(relevant.contains("Builds Android applications"))
    }
    @Test fun memoryLengthIsBounded() {
        assertTrue(db.saveMemory("Personal","x".repeat(700),"source")); assertEquals(500,db.memories(null).first().content.length)
    }
    @Test fun semanticRetrievalUsesStoredVectors() {
        db.saveMemory("Personal","Lives in India","a"); db.saveMemory("Projects","Building an Android application","b")
        db.setMemoryEmbedding(db.findMemoryId("Lives in India","a"),floatArrayOf(1f,0f,0f))
        db.setMemoryEmbedding(db.findMemoryId("Building an Android application","b"),floatArrayOf(0f,1f,0f))
        val result=db.relevantMemories("Where is my home?",floatArrayOf(.99f,.01f,0f))
        assertTrue(result.contains("Lives in India")); assertFalse(result.contains("Building an Android application"))
    }
    @Test fun agentMemoriesShareDatabaseAndRemainScoped() {
        val id=db.saveAgentMemory("researcher","Projects","Nimble runtime is Kotlin-native")
        assertTrue(id>0); assertEquals(1,db.searchAgentMemories("Kotlin","researcher",8).size)
        assertTrue(db.searchAgentMemories("Kotlin","coder",8).isEmpty()); assertTrue(db.memories(null).any{it.id==id})
    }
    @Test fun agentReadsExistingConversationHistory() {
        val id=db.createConversation(); db.addMessage(id,"user","First turn"); db.addMessage(id,"assistant","First answer")
        val history=db.recentConversationMessages(id,24)
        assertEquals(listOf("user","assistant"),history.map{it.first}); assertEquals(listOf("First turn","First answer"),history.map{it.second})
    }
    @Test fun deletingConversationCascadesToMessages() {
        val id=db.createConversation(); db.addMessage(id,"user","Delete this"); db.deleteConversation(id)
        assertTrue(db.messages(id,20).isEmpty()); assertFalse(db.conversations(true).any{it.id==id})
    }
    @Test fun staleExtractionCannotOverwriteNewerSummary() {
        val id=db.createConversation(); db.addMessage(id,"user","First"); val latest=db.latestMessageId(id)
        assertTrue(db.setSummaryIfLatest(id,"First summary",latest)); db.addMessage(id,"user","New")
        assertFalse(db.setSummaryIfLatest(id,"Stale",latest)); assertEquals("First summary",db.summary(id))
    }
    @Test fun clearingMemoryPreservesChatMessages() {
        val id=db.createConversation(); db.addMessage(id,"user","Keep this"); db.setSummary(id,"Old"); db.saveMemory("Personal","Lives in India",id)
        db.clearAllMemory(); assertTrue(db.memories(null).isEmpty()); assertEquals("",db.summary(id)); assertEquals(1,db.messages(id,10).size)
    }
    @Test fun memoryEditInvalidatesOldEmbedding() {
        db.saveMemory("Personal","Lives in India","a"); val memory=db.memories(null).first()
        db.setMemoryEmbedding(memory.id,floatArrayOf(1f,0f)); db.updateMemory(memory.id,"Personal","Lives elsewhere")
        assertNull(db.memories(null).first().embedding)
    }
    @Test fun staleEmbeddingWritesAreContentGuarded() {
        db.saveMemory("Personal","Lives in India","a"); val memoryId=db.findMemoryId("Lives in India","a")
        db.updateMemory(memoryId,"Personal","Lives elsewhere")
        assertFalse(db.setMemoryEmbeddingForContent(memoryId,"Lives in India",floatArrayOf(1f,0f)))
        val conversation=db.createConversation(); db.setSummary(conversation,"Old"); db.setSummary(conversation,"New")
        assertFalse(db.setConversationEmbeddingForSummary(conversation,"Old",floatArrayOf(1f,0f)))
    }
    @Test fun messageSearchReturnsIds() {
        val conversation=db.createConversation(); db.addMessage(conversation,"user","Android layout question")
        val target=db.addMessage(conversation,"assistant","Use compact responsive spacing"); db.addMessage(conversation,"user","Thanks")
        val result=db.searchMessageResults("responsive spacing").single()
        assertEquals(conversation,result.conversationId); assertEquals(target,result.messageId); assertEquals("assistant",result.role)
    }
    @Test fun searchResultLoadsNearbyTurns() {
        val id=db.createConversation(); db.addMessage(id,"user","first"); db.addMessage(id,"assistant","second")
        val target=db.addMessage(id,"user","third"); db.addMessage(id,"assistant","fourth"); db.addMessage(id,"user","fifth")
        assertEquals(listOf("second","third","fourth"),db.messagesAroundMessage(id,target,1,1).map{it.content})
    }
    @Test fun oldSchemaMigrationPreservesExistingMemories() {
        db.close()
        val legacy=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath("personal_ai.db"),null)
        legacy.execSQL("CREATE TABLE memories (id INTEGER PRIMARY KEY AUTOINCREMENT, category TEXT NOT NULL, content TEXT NOT NULL, source_id TEXT NOT NULL DEFAULT '', pinned INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL)")
        legacy.execSQL("CREATE TABLE conversations (id TEXT PRIMARY KEY, title TEXT NOT NULL, summary TEXT NOT NULL DEFAULT '', pinned INTEGER NOT NULL DEFAULT 0, archived INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL)")
        legacy.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, conversation_id TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE, role TEXT NOT NULL, content TEXT NOT NULL, created_at INTEGER NOT NULL)")
        legacy.execSQL("INSERT INTO memories(category,content,source_id,updated_at) VALUES('Personal','Existing fact','legacy',1)")
        legacy.version=1; legacy.close(); db=AppDb(context)
        assertEquals("Existing fact",db.memories(null).first().content)
        assertEquals(1,db.searchAgentMemories("Existing fact","default",8).size)
    }
}
