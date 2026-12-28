package com.personalai.app.memory;

import com.personalai.app.AppDb;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Versioned, bounded JSON backup format for saved memories. No database schema changes required. */
public final class MemoryBackupManager {
    public static final int FORMAT_VERSION = 1;
    public static final int MAX_IMPORT_BYTES = 2 * 1024 * 1024;
    public static final int MAX_IMPORT_ITEMS = 1000;

    public interface ImportedMemoryListener {
        void onImported(long memoryId, String content);
    }

    private MemoryBackupManager() {}

    public static int write(AppDb database, OutputStream output) throws Exception {
        if (database == null || output == null) throw new IllegalArgumentException("Database and output are required.");
        JSONArray items = new JSONArray();
        for (AppDb.Memory memory : database.memories(null)) {
            items.put(new JSONObject()
                    .put("category", memory.category)
                    .put("content", memory.content)
                    .put("source_id", memory.sourceId == null ? "" : memory.sourceId)
                    .put("pinned", memory.pinned));
        }
        if (items.length() > MAX_IMPORT_ITEMS) {
            throw new IllegalArgumentException("Memory backup contains too many items (1000 maximum).");
        }
        JSONObject export = new JSONObject().put("version", FORMAT_VERSION).put("memories", items);
        byte[] bytes = export.toString(2).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_IMPORT_BYTES) {
            throw new IllegalArgumentException("Memory backup is too large (2 MB maximum).");
        }
        output.write(bytes);
        output.flush();
        return items.length();
    }

    public static int read(AppDb database, InputStream input,
                           ImportedMemoryListener listener) throws Exception {
        if (database == null || input == null) throw new IllegalArgumentException("Database and input are required.");
        byte[] bytes;
        try (InputStream source = input; ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[8192];
            int count;
            int total = 0;
            while ((count = source.read(chunk)) != -1) {
                total += count;
                if (total > MAX_IMPORT_BYTES) {
                    throw new IllegalArgumentException("Memory import file is too large (2 MB maximum).");
                }
                buffer.write(chunk, 0, count);
            }
            bytes = buffer.toByteArray();
        }

        JSONObject backup = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        if (backup.optInt("version", -1) != FORMAT_VERSION) {
            throw new IllegalArgumentException("Unsupported memory backup version.");
        }
        JSONArray items = backup.optJSONArray("memories");
        if (items == null) throw new IllegalArgumentException("This file does not contain a memories array.");
        if (items.length() > MAX_IMPORT_ITEMS) {
            throw new IllegalArgumentException("Memory backup contains too many items (1000 maximum).");
        }

        int imported = 0;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            String content = item.optString("content", "").trim();
            if (content.isEmpty()) continue;
            String category = item.optString("category", "Other");
            String sourceId = item.optString("source_id", "");
            if (!database.saveMemory(category, content, sourceId)) continue;
            long memoryId = database.findMemoryId(content, sourceId);
            if (memoryId > 0 && item.optBoolean("pinned", false)) {
                database.toggleMemoryPin(memoryId, true);
            }
            if (memoryId > 0 && listener != null) listener.onImported(memoryId, content);
            imported++;
        }
        return imported;
    }
}
