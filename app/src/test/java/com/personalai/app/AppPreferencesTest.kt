package com.personalai.app
import android.content.Context
import com.personalai.app.data.preferences.AppPreferences
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class AppPreferencesTest {
 @Test fun keepsLegacyPreferenceFileAndValues() {
  RuntimeEnvironment.getApplication().getSharedPreferences(AppPreferences.FILE_NAME,Context.MODE_PRIVATE).edit().clear().apply()
  AppPreferences(RuntimeEnvironment.getApplication()).apply { putString("active_provider","existing-provider"); putBoolean("semantic_memory",true) }
  val reopened=AppPreferences(RuntimeEnvironment.getApplication())
  assertEquals("MainActivity",AppPreferences.FILE_NAME); assertEquals("existing-provider",reopened.getString("active_provider","")); assertTrue(reopened.getBoolean("semantic_memory",false))
 }
}
