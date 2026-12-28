package com.personalai.app.agent

import com.personalai.app.agent.tools.formatTavilyResponse
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TavilySearchClientTest {
    @Test fun formatsAnswerAndSourceLinks() {
        val response = JSONObject()
            .put("query", "Kotlin Android")
            .put("answer", "Kotlin is supported for Android development.")
            .put("results", JSONArray().put(
                JSONObject()
                    .put("title", "Android Developers")
                    .put("url", "https://developer.android.com/kotlin")
                    .put("content", "Official Kotlin guidance for Android.")
            ))
        val output = formatTavilyResponse(response)
        assertTrue(output.contains("Kotlin is supported"))
        assertTrue(output.contains("Android Developers"))
        assertTrue(output.contains("https://developer.android.com/kotlin"))
        assertTrue(output.contains("Official Kotlin guidance"))
    }

    @Test fun ignoresNonWebSourceUrls() {
        val response = JSONObject().put("results", JSONArray().put(
            JSONObject().put("title", "Unsafe").put("url", "javascript:alert(1)").put("content", "ignore")
        ))
        val output = formatTavilyResponse(response)
        assertFalse(output.contains("javascript:"))
        assertTrue(output.contains("no usable search results"))
    }

    @Test fun handlesEmptyResultSet() {
        val output = formatTavilyResponse(JSONObject().put("query", "nothing").put("results", JSONArray()))
        assertTrue(output.contains("Tavily returned no usable search results."))
    }
}
