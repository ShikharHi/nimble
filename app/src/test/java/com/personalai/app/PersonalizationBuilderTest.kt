package com.personalai.app
import com.personalai.app.core.PersonalizationBuilder
import com.personalai.app.data.preferences.AppPreferences
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class PersonalizationBuilderTest {
 @Test fun combinesPersonalPreferencesAndProviderInstructions() {
  val preferences=AppPreferences(RuntimeEnvironment.getApplication())
  preferences.shared().edit().clear().putString("ai_name","Companion").putString("preferred_name","Sir").putString("personality","Warm and precise").putBoolean("detailed_responses",true).apply()
  val config=ApiConfig().apply { systemPrompt="Keep answers grounded." }
  PersonalizationBuilder.apply(config,preferences)
  assertTrue(config.systemPrompt!!.contains("You are Companion")); assertTrue(config.systemPrompt.contains("Address the user as Sir"))
  assertTrue(config.systemPrompt.contains("Warm and precise")); assertTrue(config.systemPrompt.contains("step-by-step")); assertTrue(config.systemPrompt.contains("Keep answers grounded."))
 }
}
