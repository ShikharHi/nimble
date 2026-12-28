package com.personalai.app.memory

import android.app.Activity
import android.content.Intent
import android.net.Uri
import com.personalai.app.AppDb
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

/** Owns document-picker intents and background I/O for memory backups. */
class MemoryBackupController(
    private val activity: Activity,
    private val database: AppDb,
    private val memoryManager: MemoryManager,
    private val backgroundExecutor: Executor,
    private val listener: Listener
) {
    interface Listener {
        fun onMessage(message: String)
        fun onImportCompleted(count: Int)
    }

    fun exportMemories() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "nimble-memories.json")
        }
        activity.startActivityForResult(intent, REQUEST_EXPORT)
    }

    fun importMemories() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        activity.startActivityForResult(intent, REQUEST_IMPORT)
    }

    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != REQUEST_EXPORT && requestCode != REQUEST_IMPORT) return false
        val uri = data?.data ?: return true
        if (resultCode != Activity.RESULT_OK) return true
        if (requestCode == REQUEST_EXPORT) write(uri) else read(uri)
        return true
    }

    private fun write(uri: Uri) = executeIo {
        try {
            val output: OutputStream = activity.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open the selected file.")
            output.use {
                val count = MemoryBackupManager.write(database, it)
                postMessage("Exported $count memories.")
            }
        } catch (error: Exception) {
            postMessage("Memory export failed: ${error.message ?: "Unknown error."}")
        }
    }

    private fun read(uri: Uri) = executeIo {
        try {
            val input: InputStream = activity.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not open the selected file.")
            val imported = MemoryBackupManager.read(database, input) { id, content ->
                memoryManager.queueEmbedding(backgroundExecutor, id, content)
            }
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                listener.onImportCompleted(imported)
                listener.onMessage("Imported $imported new memories.")
            }
        } catch (error: Exception) {
            postMessage("Memory import failed: ${error.message ?: "Unknown error."}")
        }
    }

    private fun executeIo(work: () -> Unit) {
        try { backgroundExecutor.execute(work) }
        catch (_: RejectedExecutionException) { postMessage("Could not start memory backup operation.") }
    }

    private fun postMessage(message: String) {
        activity.runOnUiThread {
            if (!activity.isFinishing && !activity.isDestroyed) listener.onMessage(message)
        }
    }

    companion object {
        const val REQUEST_EXPORT = 4101
        const val REQUEST_IMPORT = 4102
    }
}
