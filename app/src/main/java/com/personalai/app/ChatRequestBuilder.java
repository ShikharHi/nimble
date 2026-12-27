package com.personalai.app;

import org.json.JSONArray;
import org.json.JSONObject;

final class ChatRequestBuilder {
    static JSONObject build(ApiConfig config, JSONArray messages, boolean streaming) throws Exception {
        JSONObject request = new JSONObject();
        request.put("model", config.model.trim());
        request.put("messages", messages);
        request.put("temperature", Math.max(0.0, Math.min(config.temperature, 2.0)));
        request.put("max_tokens", Math.max(1, config.maxTokens));
        request.put("stream", streaming);
        return request;
    }
    private ChatRequestBuilder() {}
}
