package com.personalai.app;

import org.json.JSONObject;

public final class ApiConfig {
    public String id;
    public String name;
    public String baseUrl;
    public String model;
    public String token;
    public String systemPrompt;
    public String headers;
    public double temperature = 0.7;
    public int maxTokens = 1200;
    public int contextWindow = 8192;
    public int timeoutSeconds = 90;
    public boolean streaming = true;

    JSONObject toJson(boolean includeSecret) throws Exception {
        JSONObject json = new JSONObject();
        json.put("id", id);
        json.put("name", name);
        json.put("baseUrl", baseUrl);
        json.put("model", model);
        json.put("temperature", temperature);
        json.put("maxTokens", maxTokens);
        json.put("contextWindow", contextWindow);
        json.put("timeoutSeconds", timeoutSeconds);
        json.put("streaming", streaming);
        json.put("systemPrompt", systemPrompt);
        json.put("headers", headers);
        if (includeSecret) json.put("token", token);
        return json;
    }

    static ApiConfig fromJson(JSONObject json) {
        ApiConfig config = new ApiConfig();
        config.id = json.optString("id");
        config.name = json.optString("name", "My provider");
        config.baseUrl = json.optString("baseUrl");
        config.model = json.optString("model");
        config.systemPrompt = json.optString("systemPrompt", "");
        config.headers = json.optString("headers", "");
        config.temperature = json.optDouble("temperature", 0.7);
        config.maxTokens = json.optInt("maxTokens", 1200);
        config.contextWindow = json.optInt("contextWindow", 8192);
        config.timeoutSeconds = json.optInt("timeoutSeconds", 90);
        config.streaming = json.optBoolean("streaming", true);
        return config;
    }
}
