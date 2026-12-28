package com.personalai.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class AppDb extends SQLiteOpenHelper {
    public static final class Conversation {
        public String id, title, summary;
        public boolean pinned, archived;
        public long updatedAt;
    }
    public static final class SearchResult {
        public final long messageId;
        public final String conversationId;
        public final String conversationTitle;
        public final String role;
        public final String content;

        SearchResult(long messageId, String conversationId, String conversationTitle,
                     String role, String content) {
            this.messageId = messageId;
            this.conversationId = conversationId;
            this.conversationTitle = conversationTitle;
            this.role = role;
            this.content = content;
        }
    }

    public static final class Memory {
        public long id;
        public String category, content, sourceId;
        public boolean pinned;
        public byte[] embedding;
    }

    public AppDb(Context context) { super(context, "personal_ai.db", null, 3); }

    @Override public void onConfigure(SQLiteDatabase db) { db.setForeignKeyConstraintsEnabled(true); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE conversations (id TEXT PRIMARY KEY, title TEXT NOT NULL, summary TEXT NOT NULL DEFAULT '', pinned INTEGER NOT NULL DEFAULT 0, archived INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL, embedding BLOB)");
        db.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, conversation_id TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE, role TEXT NOT NULL, content TEXT NOT NULL, created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX messages_conversation_idx ON messages(conversation_id, id)");
        db.execSQL("CREATE TABLE memories (id INTEGER PRIMARY KEY AUTOINCREMENT, category TEXT NOT NULL, content TEXT NOT NULL, source_id TEXT NOT NULL DEFAULT '', pinned INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL, embedding BLOB)");
        db.execSQL("CREATE INDEX memories_category_idx ON memories(category)");
        db.execSQL("CREATE TABLE providers (id TEXT PRIMARY KEY, config_json TEXT NOT NULL)");
        db.execSQL("PRAGMA foreign_keys=ON");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE memories ADD COLUMN embedding BLOB");
        if (oldVersion < 3) db.execSQL("ALTER TABLE conversations ADD COLUMN embedding BLOB");
    }

    public String createConversation() {
        String id = UUID.randomUUID().toString();
        ContentValues values = new ContentValues();
        values.put("id", id); values.put("title", "New conversation"); values.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().insertOrThrow("conversations", null, values);
        return id;
    }

    public List<Conversation> conversations(boolean includeArchived) {
        ArrayList<Conversation> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("conversations", null, includeArchived ? null : "archived=0",
                null, null, null, "pinned DESC, updated_at DESC")) {
            while (c.moveToNext()) {
                Conversation item = new Conversation();
                item.id = c.getString(c.getColumnIndexOrThrow("id"));
                item.title = c.getString(c.getColumnIndexOrThrow("title"));
                item.summary = c.getString(c.getColumnIndexOrThrow("summary"));
                item.pinned = c.getInt(c.getColumnIndexOrThrow("pinned")) != 0;
                item.archived = c.getInt(c.getColumnIndexOrThrow("archived")) != 0;
                item.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
                result.add(item);
            }
        }
        return result;
    }

    public long addMessage(String conversationId, String role, String content) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long messageId = insertMessageAndUpdateConversation(db, conversationId, role, content);
            db.setTransactionSuccessful();
            return messageId;
        } finally {
            db.endTransaction();
        }
    }

    private long insertMessageAndUpdateConversation(SQLiteDatabase db, String conversationId, String role, String content) {
        long now = System.currentTimeMillis();
        ContentValues values = new ContentValues();
        values.put("conversation_id", conversationId); values.put("role", role);
        values.put("content", content); values.put("created_at", now);
        long messageId = db.insertOrThrow("messages", null, values);
        db.execSQL("UPDATE conversations SET updated_at=? WHERE id=?", new Object[]{now, conversationId});
        if ("user".equals(role)) {
            try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM messages WHERE conversation_id=? AND role='user'", new String[]{conversationId})) {
                if (c.moveToFirst() && c.getInt(0) == 1) {
                    ContentValues title = new ContentValues();
                    title.put("title", content.length() > 48 ? content.substring(0, 48) : content);
                    db.update("conversations", title, "id=?", new String[]{conversationId});
                }
            }
        }
        return messageId;
    }

    public List<ChatMessage> messages(String conversationId, int limit) {
        ArrayList<ChatMessage> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,role,content,created_at FROM messages WHERE conversation_id=? ORDER BY id DESC LIMIT ?",
                new String[]{conversationId, Integer.toString(limit)})) {
            while (c.moveToNext()) {
                ChatMessage item = new ChatMessage(c.getString(1), c.getString(2));
                item.id = c.getLong(0); item.createdAt = c.getLong(3); result.add(0, item);
            }
        }
        return result;
    }

    public List<ChatMessage> messagesAroundMessage(String conversationId, long messageId,
                                                    int before, int after) {
        int count;
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM messages WHERE conversation_id=? AND id<=?",
                new String[]{conversationId, Long.toString(messageId)})) {
            count = cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
        if (count == 0) return messages(conversationId, Math.max(1, before + after + 1));
        int limit = Math.max(1, before + after + 1);
        int offset = Math.max(0, count - Math.max(0, before) - 1);
        ArrayList<ChatMessage> result = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id,role,content,created_at FROM messages WHERE conversation_id=? "
                        + "ORDER BY id ASC LIMIT ? OFFSET ?",
                new String[]{conversationId, Integer.toString(limit), Integer.toString(offset)})) {
            while (cursor.moveToNext()) {
                ChatMessage message = new ChatMessage(cursor.getString(1), cursor.getString(2));
                message.id = cursor.getLong(0);
                message.createdAt = cursor.getLong(3);
                result.add(message);
            }
        }
        return result;
    }

    void replaceLastMessage(String conversationId, String role, String content) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("messages", "id=(SELECT id FROM messages WHERE conversation_id=? ORDER BY id DESC LIMIT 1)",
                    new String[]{conversationId});
            insertMessageAndUpdateConversation(db, conversationId, role, content);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
    void removeLastAssistant(String conversationId) {
        getWritableDatabase().delete("messages",
                "id=(SELECT id FROM messages WHERE conversation_id=? AND role='assistant' ORDER BY id DESC LIMIT 1)",
                new String[]{conversationId});
    }
    public boolean editUserMessageAndDeleteFollowing(String conversationId, long messageId, String content) {
        if (content == null || content.trim().isEmpty()) return false;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long now = System.currentTimeMillis();
            ContentValues edited = new ContentValues();
            edited.put("content", content.trim());
            edited.put("created_at", now);
            int changed = db.update("messages", edited,
                    "id=? AND conversation_id=? AND role='user'",
                    new String[]{Long.toString(messageId), conversationId});
            if (changed == 0) return false;

            db.delete("messages", "conversation_id=? AND id>?",
                    new String[]{conversationId, Long.toString(messageId)});

            boolean firstUserMessage;
            try (Cursor c = db.rawQuery(
                    "SELECT COUNT(*) FROM messages WHERE conversation_id=? AND role='user' AND id<?",
                    new String[]{conversationId, Long.toString(messageId)})) {
                firstUserMessage = c.moveToFirst() && c.getInt(0) == 0;
            }
            ContentValues conversation = new ContentValues();
            conversation.put("summary", "");
            conversation.put("updated_at", now);
            if (firstUserMessage) {
                conversation.put("title", content.trim().length() > 48
                        ? content.trim().substring(0, 48) : content.trim());
            }
            db.update("conversations", conversation, "id=?", new String[]{conversationId});
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    public boolean removeAssistantMessageAndFollowing(String conversationId, long messageId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            try (Cursor c = db.query("messages", new String[]{"id"}, 
                    "id=? AND conversation_id=? AND role='assistant'",
                    new String[]{Long.toString(messageId), conversationId}, null, null, null)) {
                if (!c.moveToFirst()) return false;
            }
            db.delete("messages", "conversation_id=? AND id>=?",
                    new String[]{conversationId, Long.toString(messageId)});
            ContentValues conversation = new ContentValues();
            conversation.put("summary", "");
            conversation.put("updated_at", System.currentTimeMillis());
            db.update("conversations", conversation, "id=?", new String[]{conversationId});
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    long latestMessageId(String conversationId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(MAX(id),0) FROM messages WHERE conversation_id=?",
                new String[]{conversationId})) {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        }
    }

    boolean setSummaryIfLatest(String conversationId, String summary, long expectedLatestMessageId) {
        ContentValues values = new ContentValues();
        values.put("summary", summary == null ? "" : summary);
        values.putNull("embedding");
        String where = "id=? AND EXISTS (SELECT 1 FROM messages WHERE conversation_id=? AND id=?)"
                + " AND NOT EXISTS (SELECT 1 FROM messages WHERE conversation_id=? AND id>?)";
        String[] args = {conversationId, conversationId, Long.toString(expectedLatestMessageId),
                conversationId, Long.toString(expectedLatestMessageId)};
        return getWritableDatabase().update("conversations", values, where, args) > 0;
    }

    void setSummary(String conversationId, String summary) {
        ContentValues values = new ContentValues();
        values.put("summary", summary == null ? "" : summary);
        values.putNull("embedding");
        getWritableDatabase().update("conversations", values, "id=?", new String[]{conversationId});
    }

    public List<String[]> conversationSummariesMissingEmbeddings() {
        ArrayList<String[]> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,summary FROM conversations WHERE summary IS NOT NULL AND summary<>'' AND embedding IS NULL",
                null)) {
            while (c.moveToNext()) result.add(new String[]{c.getString(0), c.getString(1)});
        }
        return result;
    }

    void setConversationEmbedding(String conversationId, float[] vector) {
        if (vector == null || vector.length == 0) return;
        ByteBuffer bytes = ByteBuffer.allocate(vector.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (float value : vector) bytes.putFloat(value);
        ContentValues values = new ContentValues();
        values.put("embedding", bytes.array());
        getWritableDatabase().update("conversations", values, "id=?", new String[]{conversationId});
    }

    public boolean setConversationEmbeddingForSummary(String conversationId, String expectedSummary, float[] vector) {
        if (vector == null || vector.length == 0) return false;
        ByteBuffer bytes = ByteBuffer.allocate(vector.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (float value : vector) bytes.putFloat(value);
        ContentValues values = new ContentValues();
        values.put("embedding", bytes.array());
        return getWritableDatabase().update("conversations", values, "id=? AND summary=?",
                new String[]{conversationId, expectedSummary}) > 0;
    }

    public String relevantConversationSummaries(String prompt, float[] queryEmbedding) {
        java.util.Set<String> queryTokens = MemoryDeduplicator.tokens(prompt);
        final java.util.ArrayList<String> matches = new java.util.ArrayList<>();
        final java.util.ArrayList<Float> scores = new java.util.ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,title,summary,pinned,embedding,updated_at FROM conversations WHERE summary IS NOT NULL AND summary<>'' ORDER BY updated_at DESC LIMIT 150",
                null)) {
            while (c.moveToNext()) {
                String summary = c.getString(2);
                java.util.Set<String> summaryTokens = MemoryDeduplicator.tokens(summary);
                int overlap = 0;
                for (String token : summaryTokens) if (queryTokens.contains(token)) overlap++;
                float semantic = cosineSimilarity(c.isNull(4) ? null : c.getBlob(4), queryEmbedding);
                boolean semanticMatch = semantic >= 0.28f;
                boolean pinned = c.getInt(3) != 0;
                if (!pinned && overlap == 0 && !semanticMatch) continue;
                String title = c.getString(1);
                String date = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT)
                        .format(new java.util.Date(c.getLong(5)));
                String line = "- [" + (title == null ? "Previous conversation" : title) + " · " + date + "] " + summary;
                matches.add(line);
                scores.add((pinned ? 2000f : 0f) + overlap * 80f + (semanticMatch ? semantic * 1000f : 0f));
            }
        }
        java.util.ArrayList<Integer> order = new java.util.ArrayList<>();
        for (int i = 0; i < matches.size(); i++) order.add(i);
        java.util.Collections.sort(order, (a, b) -> Float.compare(scores.get(b), scores.get(a)));
        StringBuilder result = new StringBuilder();
        int included = 0;
        for (int index : order) {
            if (included >= 4 || result.length() > 1600) break;
            String line = matches.get(index);
            if (result.length() > 0) result.append("\n");
            result.append(line);
            included++;
        }
        return result.toString();
    }

    public String searchMessagesAcrossConversations(String prompt, String excludedConversationId, int limit) {
        java.util.Set<String> queryTokens = MemoryDeduplicator.tokens(prompt);
        if (queryTokens.isEmpty() || limit <= 0) return "";
        final java.util.ArrayList<String> candidates = new java.util.ArrayList<>();
        final java.util.ArrayList<Integer> scores = new java.util.ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT c.title,m.role,m.content,m.created_at FROM messages m JOIN conversations c ON c.id=m.conversation_id WHERE m.conversation_id<>? ORDER BY m.id DESC LIMIT 600",
                new String[]{excludedConversationId == null ? "" : excludedConversationId})) {
            while (c.moveToNext()) {
                String content = c.getString(2);
                java.util.Set<String> tokens = MemoryDeduplicator.tokens(content);
                int overlap = 0;
                for (String token : tokens) if (queryTokens.contains(token)) overlap++;
                if (overlap == 0) continue;
                String title = c.getString(0);
                String role = c.getString(1);
                String date = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT)
                        .format(new java.util.Date(c.getLong(3)));
                String snippet = TokenEstimator.limit(content, 100);
                candidates.add("- [" + (title == null ? "Previous chat" : title) + " · " + date + "] " + role + ": " + snippet);
                scores.add(overlap * 100 + (int) (100.0 * overlap / Math.max(1, tokens.size())));
            }
        }
        java.util.ArrayList<Integer> order = new java.util.ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) order.add(i);
        java.util.Collections.sort(order, (a, b) -> Integer.compare(scores.get(b), scores.get(a)));
        StringBuilder result = new StringBuilder();
        int added = 0;
        for (int index : order) {
            if (added >= limit || result.length() > 1200) break;
            if (result.length() > 0) result.append("\n");
            result.append(candidates.get(index));
            added++;
        }
        return result.toString();
    }

    public String summary(String conversationId) {
        try (Cursor c = getReadableDatabase().query("conversations", new String[]{"summary"}, "id=?",
                new String[]{conversationId}, null, null, null)) { return c.moveToFirst() ? c.getString(0) : ""; }
    }

    public String conversationTitle(String id) {
        try (Cursor c = getReadableDatabase().query("conversations", new String[]{"title"}, "id=?",
                new String[]{id}, null, null, null)) {
            return c.moveToFirst() ? c.getString(0) : "";
        }
    }

    public void rename(String id, String title) {
        ContentValues v = new ContentValues(); v.put("title", title);
        getWritableDatabase().update("conversations", v, "id=?", new String[]{id});
    }
    public void togglePin(String id, boolean pin) {
        ContentValues v = new ContentValues(); v.put("pinned", pin ? 1 : 0);
        getWritableDatabase().update("conversations", v, "id=?", new String[]{id});
    }
    public void archive(String id) {
        ContentValues v = new ContentValues(); v.put("archived", 1);
        getWritableDatabase().update("conversations", v, "id=?", new String[]{id});
    }
    public void unarchive(String id) {
        ContentValues v = new ContentValues(); v.put("archived", 0);
        getWritableDatabase().update("conversations", v, "id=?", new String[]{id});
    }
    public void deleteConversation(String id) {
        // The messages table has ON DELETE CASCADE; deleting the parent row is atomic.
        getWritableDatabase().delete("conversations", "id=?", new String[]{id});
    }
    public List<Memory> memories(String query) {
        ArrayList<Memory> result = new ArrayList<>();
        String selection = query == null || query.trim().isEmpty() ? null : "content LIKE ?";
        String[] args = selection == null ? null : new String[]{"%" + query.trim() + "%"};
        try (Cursor c = getReadableDatabase().query("memories", null, selection, args, null, null, "pinned DESC, updated_at DESC")) {
            while (c.moveToNext()) {
                Memory m = new Memory(); m.id = c.getLong(c.getColumnIndexOrThrow("id"));
                m.category = c.getString(c.getColumnIndexOrThrow("category"));
                m.content = c.getString(c.getColumnIndexOrThrow("content"));
                m.sourceId = c.getString(c.getColumnIndexOrThrow("source_id"));
                m.pinned = c.getInt(c.getColumnIndexOrThrow("pinned")) != 0;
                int embeddingColumn = c.getColumnIndex("embedding");
                if (embeddingColumn >= 0 && !c.isNull(embeddingColumn)) m.embedding = c.getBlob(embeddingColumn);
                result.add(m);
            }
        }
        return result;
    }
    public boolean saveMemory(String category, String content, String sourceId) {
        if (content == null || content.trim().isEmpty()) return false;
        String cleanContent = content.trim();
        if (cleanContent.length() > 500) cleanContent = cleanContent.substring(0, 500).trim();
        String cleanCategory = category == null || category.trim().isEmpty() ? "Other" : category.trim();
        if (cleanCategory.length() > 40) cleanCategory = cleanCategory.substring(0, 40);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ArrayList<String> facts = new ArrayList<>();
            try (Cursor c = db.rawQuery("SELECT content FROM memories", null)) {
                while (c.moveToNext()) facts.add(c.getString(0));
            }
            if (MemoryDeduplicator.isDuplicate(facts, cleanContent)) {
                db.setTransactionSuccessful();
                return false;
            }
            ContentValues v = new ContentValues();
            v.put("category", cleanCategory);
            v.put("content", cleanContent);
            v.put("source_id", sourceId == null ? "" : sourceId);
            v.put("updated_at", System.currentTimeMillis());
            db.insertOrThrow("memories", null, v);
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }
    public void updateMemory(long id, String category, String content) {
        ContentValues v = new ContentValues(); v.put("category", category); v.put("content", content);
        v.putNull("embedding");
        v.put("updated_at", System.currentTimeMillis());
        getWritableDatabase().update("memories", v, "id=?", new String[]{Long.toString(id)});
    }
    public void toggleMemoryPin(long id, boolean pin) {
        ContentValues v = new ContentValues(); v.put("pinned", pin ? 1 : 0);
        getWritableDatabase().update("memories", v, "id=?", new String[]{Long.toString(id)});
    }
    public void deleteMemory(long id) { getWritableDatabase().delete("memories", "id=?", new String[]{Long.toString(id)}); }
    public void clearAllMemory() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("memories", null, null);
            ContentValues values = new ContentValues();
            values.put("summary", "");
            values.putNull("embedding");
            db.update("conversations", values, null, null);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void clearMemories() { getWritableDatabase().delete("memories", null, null); }
    public long findMemoryId(String content, String sourceId) {
        try (Cursor c = getReadableDatabase().query("memories", new String[]{"id"}, "content=? AND source_id=?",
                new String[]{content, sourceId == null ? "" : sourceId}, null, null, "id DESC", "1")) {
            return c.moveToFirst() ? c.getLong(0) : -1L;
        }
    }

    public void clearMemoryEmbeddings() {
        ContentValues values = new ContentValues();
        values.putNull("embedding");
        getWritableDatabase().update("memories", values, null, null);
    }

    public void clearConversationEmbeddings() {
        ContentValues values = new ContentValues();
        values.putNull("embedding");
        getWritableDatabase().update("conversations", values, null, null);
    }

    public boolean setMemoryEmbeddingForContent(long memoryId, String expectedContent, float[] vector) {
        if (vector == null || vector.length == 0) return false;
        ByteBuffer bytes = ByteBuffer.allocate(vector.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (float value : vector) bytes.putFloat(value);
        ContentValues values = new ContentValues();
        values.put("embedding", bytes.array());
        return getWritableDatabase().update("memories", values, "id=? AND content=?",
                new String[]{Long.toString(memoryId), expectedContent}) > 0;
    }

    void setMemoryEmbedding(long memoryId, float[] vector) {
        if (vector == null || vector.length == 0) return;
        ByteBuffer bytes = ByteBuffer.allocate(vector.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (float value : vector) bytes.putFloat(value);
        ContentValues values = new ContentValues();
        values.put("embedding", bytes.array());
        getWritableDatabase().update("memories", values, "id=?", new String[]{Long.toString(memoryId)});
    }

    private static float cosineSimilarity(byte[] stored, float[] query) {
        if (stored == null || query == null || stored.length != query.length * 4) return -1f;
        ByteBuffer bytes = ByteBuffer.wrap(stored).order(ByteOrder.LITTLE_ENDIAN);
        double dot = 0, leftNorm = 0, rightNorm = 0;
        for (float value : query) {
            float saved = bytes.getFloat();
            dot += saved * value;
            leftNorm += saved * saved;
            rightNorm += value * value;
        }
        if (leftNorm == 0 || rightNorm == 0) return -1f;
        return (float) (dot / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm)));
    }

    String relevantMemories(String prompt) { return relevantMemories(prompt, null); }

    public String relevantMemories(String prompt, float[] queryEmbedding) {
        List<Memory> all = memories(null);
        java.util.Set<String> queryTokens = MemoryDeduplicator.tokens(prompt);
        ArrayList<Memory> ranked = new ArrayList<>();
        final java.util.HashMap<Long, Float> scores = new java.util.HashMap<>();
        for (Memory memory : all) {
            java.util.Set<String> factTokens = MemoryDeduplicator.tokens(memory.content);
            int overlap = 0;
            for (String token : factTokens) if (queryTokens.contains(token)) overlap++;
            float semantic = cosineSimilarity(memory.embedding, queryEmbedding);
            boolean semanticMatch = semantic >= 0.28f;
            if (memory.pinned || overlap > 0 || semanticMatch) {
                ranked.add(memory);
                float score = (memory.pinned ? 2000f : 0f) + overlap * 80f
                        + (float) (80.0 * overlap / Math.max(1, factTokens.size()))
                        + (semanticMatch ? Math.max(0f, semantic) * 1000f : 0f);
                scores.put(memory.id, score);
            }
        }
        java.util.Collections.sort(ranked, (left, right) -> Float.compare(scores.get(right.id), scores.get(left.id)));
        StringBuilder result = new StringBuilder();
        int included = 0;
        for (Memory memory : ranked) {
            if (included >= 20) break;
            String line = "- [" + memory.category + "] " + memory.content;
            int extra = line.length() + (result.length() == 0 ? 0 : 1);
            if (result.length() + extra > 2500) continue;
            if (result.length() > 0) result.append("\n");
            result.append(line);
            included++;
        }
        return result.toString();
    }
    public List<String> searchMessages(String query) {
        ArrayList<String> rows = new ArrayList<>();
        for (SearchResult result : searchMessageResults(query)) {
            rows.add(result.conversationTitle + "\\n" + result.content);
        }
        return rows;
    }

    public List<SearchResult> searchMessageResults(String query) {
        ArrayList<SearchResult> rows = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) return rows;
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT m.id,m.conversation_id,c.title,m.role,m.content FROM messages m "
                        + "JOIN conversations c ON c.id=m.conversation_id "
                        + "WHERE m.content LIKE ? ORDER BY m.id DESC LIMIT 40",
                new String[]{"%" + query.trim() + "%"})) {
            while (c.moveToNext()) {
                rows.add(new SearchResult(c.getLong(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getString(4)));
            }
        }
        return rows;
    }
    public List<ApiConfig> providers() {
        ArrayList<ApiConfig> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("providers", new String[]{"config_json"}, null, null, null, null, "rowid")) {
            while (c.moveToNext()) {
                try {
                    ApiConfig config = ApiConfig.fromJson(new org.json.JSONObject(c.getString(0)));
                    result.add(config);
                } catch (Exception ignored) {}
            }
        }
        return result;
    }
    public void saveProvider(ApiConfig config) throws Exception {
        ContentValues v = new ContentValues(); v.put("id", config.id); v.put("config_json", config.toJson(false).toString());
        getWritableDatabase().insertWithOnConflict("providers", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }
    public void deleteProvider(String id) { getWritableDatabase().delete("providers", "id=?", new String[]{id}); }
}
