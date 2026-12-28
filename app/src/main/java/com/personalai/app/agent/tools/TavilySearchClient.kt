package com.personalai.app.agent.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/**
 * Small direct client for Tavily's Search API. The API key is supplied at call-time
 * so it can remain encrypted in Android Keystore and is never persisted or logged here.
 */
class TavilySearchClient {
    suspend fun search(
        apiKey: String,
        query: String,
        topic: String = "general",
        timeRange: String? = null,
        maxResults: Int = 5,
        includeAnswer: Boolean = true
    ): String = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        val cleanQuery = query.trim()
        require(key.isNotBlank()) { "Add your Tavily API key in Settings → Web search before searching." }
        require(cleanQuery.isNotBlank()) { "A web search query is required." }
        require(cleanQuery.length <= 500) { "Web search query must be 500 characters or fewer." }
        require(topic in TOPICS) { "Unsupported Tavily search topic." }
        require(timeRange == null || timeRange in TIME_RANGES) { "Unsupported Tavily time range." }

        val payload = JSONObject()
            .put("query", cleanQuery)
            .put("search_depth", "basic")
            .put("topic", topic)
            .put("max_results", maxResults.coerceIn(1, 5))
            .put("include_answer", includeAnswer)
            .put("include_raw_content", false)
            .put("safe_search", true)
        if (!timeRange.isNullOrBlank()) payload.put("time_range", timeRange)

        val connection = (URL(ENDPOINT).openConnection() as HttpsURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = false
            doOutput = true
            setRequestProperty("Authorization", "Bearer $key")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        try {
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty().take(MAX_RESPONSE_CHARS)
            if (status !in 200..299) {
                val detail = runCatching {
                    val error = JSONObject(body)
                    error.optString("detail").takeIf(String::isNotBlank)
                        ?: error.optJSONObject("error")?.optString("message")?.takeIf(String::isNotBlank)
                }.getOrNull()
                val safeDetail = detail?.replace(key, "[redacted]")?.take(240)
                throw IllegalStateException(
                    safeDetail?.let { "Tavily request failed (HTTP $status): $it" }
                        ?: "Tavily request failed (HTTP $status). Check the API key and account."
                )
            }
            formatTavilyResponse(JSONObject(body))
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val ENDPOINT = "https://api.tavily.com/search"
        private const val MAX_RESPONSE_CHARS = 1_000_000
        private val TOPICS = setOf("general", "news", "finance")
        private val TIME_RANGES = setOf("day", "week", "month", "year")
    }
}

internal fun formatTavilyResponse(response: JSONObject): String = buildString {
    val query = response.optString("query").trim()
    val answer = response.optString("answer").trim()
    if (query.isNotBlank()) append("Web search: ").append(query).append('\n')
    if (answer.isNotBlank()) append("\nAnswer: ").append(answer).append('\n')
    val results = response.optJSONArray("results") ?: JSONArray()
    var included = 0
    for (index in 0 until results.length()) {
        if (included >= 5) break
        val item = results.optJSONObject(index) ?: continue
        val title = item.optString("title").trim().ifBlank { "Untitled source" }
        val url = item.optString("url").trim()
        val uri = runCatching { URI(url) }.getOrNull()
        if (uri == null || uri.scheme !in setOf("https", "http") || uri.host.isNullOrBlank()) continue
        val snippet = item.optString("content").trim()
        included++
        append("\n").append(included).append(". ").append(title.take(240))
        append("\nURL: ").append(url.take(2_000))
        if (snippet.isNotBlank()) append("\n").append(snippet.take(1_200))
        append('\n')
    }
    if (included == 0 && answer.isBlank()) append("\nTavily returned no usable search results.")
}.trim().take(8_500)
