package com.personalai.app;

import com.personalai.app.memory.MemoryBackupManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public final class MemoryBackupManagerTest {
    private AppDb database;

    @Before public void setUp() {
        RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db");
        database = new AppDb(RuntimeEnvironment.getApplication());
    }

    @After public void tearDown() {
        if (database != null) database.close();
        RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db");
    }

    @Test public void exportAndImportPreserveCategoryContentAndPinState() throws Exception {
        assertTrue(database.saveMemory("Preferences", "Prefers compact interfaces", ""));
        AppDb.Memory saved = database.memories(null).get(0);
        database.toggleMemoryPin(saved.id, true);

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertEquals(1, MemoryBackupManager.write(database, output));

        database.clearMemories();
        int imported = MemoryBackupManager.read(database,
                new ByteArrayInputStream(output.toByteArray()), null);

        assertEquals(1, imported);
        AppDb.Memory restored = database.memories(null).get(0);
        assertEquals("Preferences", restored.category);
        assertEquals("Prefers compact interfaces", restored.content);
        assertTrue(restored.pinned);
        assertNull(restored.embedding);
    }

    @Test public void importSkipsDuplicatesAndIgnoresEmptyEntries() throws Exception {
        String json = "{\"version\":1,\"memories\":["
                + "{\"category\":\"Personal\",\"content\":\"Lives in India\"},"
                + "{\"category\":\"Personal\",\"content\":\"Lives in India\"},"
                + "{\"category\":\"Other\",\"content\":\"  \"}]}";

        int imported = MemoryBackupManager.read(database,
                new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), null);

        assertEquals(1, imported);
        assertEquals(1, database.memories(null).size());
    }

    @Test public void unsupportedFormatVersionIsRejected() throws Exception {
        String json = "{\"version\":2,\"memories\":[]}";
        try {
            MemoryBackupManager.read(database,
                    new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), null);
            fail("Expected an unsupported-version error");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("Unsupported"));
        }
    }

    @Test public void oversizedBackupIsRejectedBeforeParsing() throws Exception {
        byte[] oversized = new byte[MemoryBackupManager.MAX_IMPORT_BYTES + 1];
        try {
            MemoryBackupManager.read(database, new ByteArrayInputStream(oversized), null);
            fail("Expected a file-size error");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("2 MB"));
        }
        assertTrue(database.memories(null).isEmpty());
    }

    @Test public void importRejectsMoreThanOneThousandRecords() throws Exception {
        StringBuilder json = new StringBuilder("{\"version\":1,\"memories\":[");
        for (int i = 0; i <= MemoryBackupManager.MAX_IMPORT_ITEMS; i++) {
            if (i > 0) json.append(',');
            json.append("{\"content\":\"Unique fact ").append(i).append("\"}");
        }
        json.append("]}");
        try {
            MemoryBackupManager.read(database,
                    new ByteArrayInputStream(json.toString().getBytes(StandardCharsets.UTF_8)), null);
            fail("Expected item-count validation");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("1000"));
        }
        assertFalse(database.memories(null).size() > 0);
    }
    @Test public void exportRejectsMoreThanOneThousandMemories() throws Exception {
        for (int i = 0; i <= MemoryBackupManager.MAX_IMPORT_ITEMS; i++) {
            assertTrue(database.saveMemory("Other", "Export fact " + i, ""));
        }
        try {
            MemoryBackupManager.write(database, new ByteArrayOutputStream());
            fail("Expected export item-count validation");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("1000"));
        }
    }

    @Test public void exportRejectsPayloadsLargerThanImportLimit() throws Exception {
        String largeSourcePrefix = repeat("source-ref-", 600);
        for (int i = 0; i < 400; i++) {
            assertTrue(database.saveMemory("Other", "memalpha" + i + " quantumdelta" + i + " nebulacode" + i,
                    largeSourcePrefix + i));
        }
        try {
            MemoryBackupManager.write(database, new ByteArrayOutputStream());
            fail("Expected export size validation");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("2 MB"));
        }
    }

    private String repeat(String value, int count) {
        StringBuilder result = new StringBuilder(value.length() * count);
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }

}
