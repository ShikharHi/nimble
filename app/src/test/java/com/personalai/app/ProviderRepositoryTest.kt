package com.personalai.app
import com.personalai.app.data.preferences.AppPreferences
import com.personalai.app.data.repositories.ProviderRepository
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class ProviderRepositoryTest {
 private lateinit var database:AppDb
 private lateinit var repository:ProviderRepository
 @Before fun setUp() {
  RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db"); database=AppDb(RuntimeEnvironment.getApplication())
  val preferences=AppPreferences(RuntimeEnvironment.getApplication()); preferences.remove("active_provider")
  repository=ProviderRepository(database,SecretStore(RuntimeEnvironment.getApplication()),preferences)
 }
 @After fun tearDown() { if(::database.isInitialized) database.close(); RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db") }
 @Test fun savesProfileAndPersistsActiveSelection() {
  val config=ApiConfig().apply { id="provider-one"; name="Local test provider"; baseUrl="http://127.0.0.1:11434/v1"; model="test-model"; token="" }
  repository.save(config); repository.setActiveId(config.id!!)
  assertEquals("provider-one",repository.activeId()); assertEquals(1,repository.all().size)
  assertEquals("Local test provider",repository.activeConfig()!!.name); assertEquals("",repository.activeConfig()!!.token)
 }
 @Test fun deletingActiveProviderRemovesProfileAndPointer() {
  val config=ApiConfig().apply { id="provider-two"; name="Disposable"; baseUrl="https://example.com/v1"; model="test-model"; token="" }
  repository.save(config); repository.setActiveId(config.id); repository.delete(config.id!!)
  assertEquals("",repository.activeId()); assertEquals(0,repository.all().size); assertNull(repository.activeConfig())
 }
}
