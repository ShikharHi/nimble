package com.personalai.app

import org.json.JSONArray
import org.json.JSONObject

internal object ChatRequestBuilder {
    @JvmStatic fun build(config: ApiConfig, messages: JSONArray, streaming: Boolean): JSONObject =
        JSONObject().put("model", config.model?.trim().orEmpty())
            .put("messages", messages)
            .put("temperature", config.temperature.coerceIn(0.0, 2.0))
            .put("max_tokens", config.maxTokens.coerceAtLeast(1))
            .put("stream", streaming)
}
