package com.personalai.app

import org.json.JSONObject
import java.io.IOException

internal object SseParser {
    @JvmStatic @Throws(IOException::class)
    fun content(data: String?): String? {
        if (data.isNullOrBlank() || data.trim() == "[DONE]") return null
        return try {
            val choices = JSONObject(data).optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            choices.getJSONObject(0).optJSONObject("delta")?.optString("content", "")?.takeIf { it.isNotEmpty() }
        } catch (error: Exception) {
            throw IOException("Malformed SSE event", error)
        }
    }
}
