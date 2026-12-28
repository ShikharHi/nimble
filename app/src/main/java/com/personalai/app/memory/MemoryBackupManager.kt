package com.personalai.app.memory

import com.personalai.app.AppDb
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets

/** Versioned, size-bounded JSON export/import for locally saved memories. */
object MemoryBackupManager {
    const val FORMAT_VERSION = 1
    const val MAX_IMPORT_BYTES = 2 * 1024 * 1024
    const val MAX_IMPORT_ITEMS = 1000

    fun interface ImportedMemoryListener {
        fun onImported(memoryId: Long, content: String)
    }

    @JvmStatic fun write(database: AppDb?, output: OutputStream?): Int {
        requireNotNull(database) { "Database and output are required." }
        requireNotNull(output) { "Database and output are required." }
        val items = JSONArray()
        database.memories(null).forEach { memory ->
            items.put(JSONObject().put("category", memory.category).put("content", memory.content)
                .put("source_id", memory.sourceId).put("pinned", memory.pinned))
        }
        require(items.length() <= MAX_IMPORT_ITEMS) { "Memory backup contains too many items (1000 maximum)." }
        val bytes = JSONObject().put("version", FORMAT_VERSION).put("memories", items)
            .toString(2).toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= MAX_IMPORT_BYTES) { "Memory backup is too large (2 MB maximum)." }
        output.write(bytes); output.flush()
        return items.length()
    }

    @JvmStatic fun read(database: AppDb?, input: InputStream?, listener: ImportedMemoryListener? = null): Int {
        requireNotNull(database) { "Database and input are required." }
        requireNotNull(input) { "Database and input are required." }
        val bytes = ByteArrayOutputStream().use { buffer ->
            input.use { source ->
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = source.read(chunk)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_IMPORT_BYTES) { "Memory import file is too large (2 MB maximum)." }
                    buffer.write(chunk, 0, count)
                }
            }
            buffer.toByteArray()
        }
        val backup = JSONObject(String(bytes, StandardCharsets.UTF_8))
        require(backup.optInt("version", -1) == FORMAT_VERSION) { "Unsupported memory backup version." }
        val items = backup.optJSONArray("memories")
            ?: throw IllegalArgumentException("This file does not contain a memories array.")
        require(items.length() <= MAX_IMPORT_ITEMS) { "Memory backup contains too many items (1000 maximum)." }
        var imported = 0
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val content = item.optString("content", "").trim()
            if (content.isEmpty()) continue
            val category = item.optString("category", "Other")
            val sourceId = item.optString("source_id", "")
            if (!database.saveMemory(category, content, sourceId)) continue
            val memoryId = database.findMemoryId(content, sourceId)
            if (memoryId > 0 && item.optBoolean("pinned", false)) database.toggleMemoryPin(memoryId, true)
            if (memoryId > 0) listener?.onImported(memoryId, content)
            imported++
        }
        return imported
    }
}
