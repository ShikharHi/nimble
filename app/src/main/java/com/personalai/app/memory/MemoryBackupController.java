package com.personalai.app.memory;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;

import com.personalai.app.AppDb;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.Executor;

/** Owns Android document-provider intents and versioned memory backup I/O. */
public final class MemoryBackupController {
    public static final int REQUEST_EXPORT = 4101;
    public static final int REQUEST_IMPORT = 4102;

    public interface Listener {
        void onMessage(String message);
        void onImportCompleted(int count);
    }

    private final Activity activity;
    private final AppDb database;
    private final MemoryManager memoryManager;
    private final Executor backgroundExecutor;
    private final Listener listener;

    public MemoryBackupController(Activity activity, AppDb database, MemoryManager memoryManager,
                                  Executor backgroundExecutor, Listener listener) {
        this.activity = activity;
        this.database = database;
        this.memoryManager = memoryManager;
        this.backgroundExecutor = backgroundExecutor;
        this.listener = listener;
    }

    public void exportMemories() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "personal-ai-memories.json");
        activity.startActivityForResult(intent, REQUEST_EXPORT);
    }

    public void importMemories() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        activity.startActivityForResult(intent, REQUEST_IMPORT);
    }

    public boolean onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQUEST_EXPORT && requestCode != REQUEST_IMPORT) return false;
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return true;
        Uri uri = data.getData();
        if (requestCode == REQUEST_EXPORT) write(uri);
        else read(uri);
        return true;
    }

    private void write(Uri uri) {
        try (OutputStream output = activity.getContentResolver().openOutputStream(uri)) {
            if (output == null) throw new IllegalStateException("Could not open the selected file.");
            int count = MemoryBackupManager.write(database, output);
            listener.onMessage("Exported " + count + " memories.");
        } catch (Exception error) {
            listener.onMessage("Memory export failed: " + readable(error));
        }
    }

    private void read(Uri uri) {
        try (InputStream input = activity.getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IllegalStateException("Could not open the selected file.");
            int imported = MemoryBackupManager.read(database, input,
                    (memoryId, content) -> memoryManager.queueEmbedding(backgroundExecutor, memoryId, content));
            listener.onImportCompleted(imported);
            listener.onMessage("Imported " + imported + " new memories.");
        } catch (Exception error) {
            listener.onMessage("Memory import failed: " + readable(error));
        }
    }

    private String readable(Exception error) {
        return error.getMessage() == null ? "Unknown error." : error.getMessage();
    }
}
