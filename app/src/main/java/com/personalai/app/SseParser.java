package com.personalai.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;

final class SseParser {
    static String content(String data) throws IOException {
        if (data == null || data.trim().isEmpty() || "[DONE]".equals(data.trim())) return null;
        try {
            JSONObject event = new JSONObject(data);
            JSONArray choices = event.optJSONArray("choices");
            if (choices == null || choices.length() == 0) return null;
            JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
            if (delta == null) return null;
            String value = delta.optString("content", "");
            return value.isEmpty() ? null : value;
        } catch (Exception e) {
            throw new IOException("Malformed SSE event", e);
        }
    }
    private SseParser() {}
}
