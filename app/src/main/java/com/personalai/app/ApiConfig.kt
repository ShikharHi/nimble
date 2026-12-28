package com.personalai.app

import org.json.JSONObject

class ApiConfig {
    @JvmField var id: String? = null
    @JvmField var name: String? = null
    @JvmField var baseUrl: String? = null
    @JvmField var model: String? = null
    @JvmField var token: String? = null
    @JvmField var systemPrompt: String? = null
    @JvmField var headers: String? = null
    @JvmField var temperature: Double = 0.7
    @JvmField var maxTokens: Int = 1200
    @JvmField var contextWindow: Int = 8192
    @JvmField var timeoutSeconds: Int = 90
    @JvmField var streaming: Boolean = true

    fun toJson(includeSecret: Boolean): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("baseUrl", baseUrl); put("model", model)
        put("temperature", temperature); put("maxTokens", maxTokens); put("contextWindow", contextWindow)
        put("timeoutSeconds", timeoutSeconds); put("streaming", streaming)
        put("systemPrompt", systemPrompt); put("headers", headers)
        if (includeSecret) put("token", token)
    }

    companion object {
        @JvmStatic fun fromJson(json: JSONObject): ApiConfig = ApiConfig().apply {
            id = json.optString("id")
            name = json.optString("name", "My provider")
            baseUrl = json.optString("baseUrl")
            model = json.optString("model")
            systemPrompt = json.optString("systemPrompt", "")
            headers = json.optString("headers", "")
            temperature = json.optDouble("temperature", 0.7)
            maxTokens = json.optInt("maxTokens", 1200)
            contextWindow = json.optInt("contextWindow", 8192)
            timeoutSeconds = json.optInt("timeoutSeconds", 90)
            streaming = json.optBoolean("streaming", true)
        }
    }
}
