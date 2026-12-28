package com.personalai.app

import com.personalai.app.memory.MemoryBackupManager
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class MemoryBackupManagerTest {
 private lateinit var database:AppDb
 @Before fun setUp() { RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db"); database=AppDb(RuntimeEnvironment.getApplication()) }
 @After fun tearDown() { if(::database.isInitialized) database.close(); RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db") }

 @Test fun exportAndImportPreserveCategoryContentAndPinState() {
  assertTrue(database.saveMemory("Preferences","Prefers compact interfaces",""))
  val saved=database.memories(null).first(); database.toggleMemoryPin(saved.id,true)
  val output=ByteArrayOutputStream(); assertEquals(1,MemoryBackupManager.write(database,output))
  database.clearMemories()
  assertEquals(1,MemoryBackupManager.read(database,ByteArrayInputStream(output.toByteArray()),null))
  val restored=database.memories(null).first()
  assertEquals("Preferences",restored.category); assertEquals("Prefers compact interfaces",restored.content)
  assertTrue(restored.pinned); assertNull(restored.embedding)
 }
 @Test fun importSkipsDuplicatesAndEmptyEntries() {
  val json="""{"version":1,"memories":[{"category":"Personal","content":"Lives in India"},{"category":"Personal","content":"Lives in India"},{"category":"Other","content":"  "}]}"""
  assertEquals(1,MemoryBackupManager.read(database,ByteArrayInputStream(json.toByteArray(StandardCharsets.UTF_8)),null))
  assertEquals(1,database.memories(null).size)
 }
 @Test fun unsupportedVersionIsRejected() {
  val json="""{"version":2,"memories":[]}"""
  val error=assertThrows(IllegalArgumentException::class.java) { MemoryBackupManager.read(database,ByteArrayInputStream(json.toByteArray()),null) }
  assertTrue(error.message!!.contains("Unsupported"))
 }
 @Test fun oversizedBackupIsRejectedBeforeParsing() {
  val bytes=ByteArray(MemoryBackupManager.MAX_IMPORT_BYTES+1)
  val error=assertThrows(IllegalArgumentException::class.java) { MemoryBackupManager.read(database,ByteArrayInputStream(bytes),null) }
  assertTrue(error.message!!.contains("2 MB")); assertTrue(database.memories(null).isEmpty())
 }
 @Test fun importRejectsMoreThanOneThousandRecords() {
  val entries=(0..MemoryBackupManager.MAX_IMPORT_ITEMS).joinToString(",") { """{"content":"Unique fact $it"}""" }
  val json="""{"version":1,"memories":[$entries]}"""
  val error=assertThrows(IllegalArgumentException::class.java) { MemoryBackupManager.read(database,ByteArrayInputStream(json.toByteArray()),null) }
  assertTrue(error.message!!.contains("1000"))
 }
 @Test fun exportRejectsMoreThanOneThousandMemories() {
  repeat(MemoryBackupManager.MAX_IMPORT_ITEMS+1) { assertTrue(database.saveMemory("Other","Export fact $it","")) }
  val error=assertThrows(IllegalArgumentException::class.java) { MemoryBackupManager.write(database,ByteArrayOutputStream()) }
  assertTrue(error.message!!.contains("1000"))
 }
}
