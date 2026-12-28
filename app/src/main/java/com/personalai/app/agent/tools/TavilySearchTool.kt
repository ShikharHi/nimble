package com.personalai.app.agent.tools

import org.json.JSONObject

/** Read-only web search backed by the user's own Tavily API key. */
class TavilySearchTool(
    private val apiKey: () -> String,
    private val client: TavilySearchClient = TavilySearchClient()
) : AgentTool {
    override val definition = ToolDefinition(
        name = "web_search",
        description = "Search the live web with Tavily when information may be current, niche, or needs sources. Returns a short answer when available plus source titles, URLs, and excerpts. Search topic can be general, news, or finance; optionally restrict results to a recent time range.",
        parameters = listOf(
            ToolParameter("query", description = "A focused natural-language web search query."),
            ToolParameter("topic", description = "Search category.", required = false, enumValues = listOf("general", "news", "finance")),
            ToolParameter("time_range", description = "Optional recency filter.", required = false, enumValues = listOf("day", "week", "month", "year"))
        )
    )

    override suspend fun execute(arguments: JSONObject, context: ToolContext): String {
        val key = apiKey().trim()
        if (key.isBlank()) {
            throw IllegalStateException("Tavily is not configured. Ask the user to add their API key in Settings → Web search.")
        }
        return client.search(
            apiKey = key,
            query = arguments.getString("query"),
            topic = arguments.optString("topic", "general").ifBlank { "general" },
            timeRange = arguments.optString("time_range").takeIf(String::isNotBlank),
            maxResults = 5,
            includeAnswer = true
        )
    }
}
