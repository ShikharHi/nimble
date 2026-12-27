package com.personalai.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class CoreTests {
    public static void main(String[] args) throws Exception {
        requestConstruction();
        streamingEvents();
        contextConstruction();
        memoryDeduplication();
        tokenBudgeting();
        providerUrlPolicy();
        System.out.println("Core tests passed.");
    }

    private static void requestConstruction() throws Exception {
        ApiConfig config = new ApiConfig();
        config.model = "custom/model";
        config.temperature = 0.6;
        config.maxTokens = 321;
        JSONArray messages = new JSONArray().put(new JSONObject().put("role", "user").put("content", "hello"));
        JSONObject body = ChatRequestBuilder.build(config, messages, true);
        check("custom/model".equals(body.getString("model")), "model selection");
        check(body.getBoolean("stream"), "stream flag");
        check(body.getInt("max_tokens") == 321, "output token limit");
        check(body.getJSONArray("messages").length() == 1, "messages included");
    }

    private static void streamingEvents() throws Exception {
        String event = "{\"choices\":[{\"delta\":{\"content\":\"hello\"}}]}";
        check("hello".equals(SseParser.content(event)), "SSE delta content");
        check(SseParser.content("[DONE]") == null, "SSE completion marker");
        check(SseParser.content("{\"choices\":[{\"delta\":{}}]}") == null, "empty SSE delta");
        boolean malformed = false;
        try { SseParser.content("not-json"); } catch (java.io.IOException expected) { malformed = true; }
        check(malformed, "malformed SSE is reported");
    }

    private static void contextConstruction() throws Exception {
        ApiConfig config = new ApiConfig();
        config.systemPrompt = "Be concise.";
        config.contextWindow = 4096;
        config.maxTokens = 200;
        List<ChatMessage> history = new ArrayList<>();
        history.add(new ChatMessage("user", "earlier"));
        history.add(new ChatMessage("assistant", "answer"));
        JSONArray context = ContextBuilder.build(config, "- [Projects] Garden planning", "Previous garden details", history);
        check(context.length() == 3, "system plus recent messages");
        String system = context.getJSONObject(0).getString("content");
        check(system.contains("Be concise.") && system.contains("Garden planning") && system.contains("Previous garden details"),
                "prompt includes configured instructions, memories, and summary");
        check("user".equals(context.getJSONObject(1).getString("role")), "message order preserved");
    }

    private static void memoryDeduplication() {
        List<String> existing = Arrays.asList("Prefers concise answers", "Project: garden redesign");
        check(MemoryDeduplicator.isDuplicate(existing, "prefers concise answers"), "case-insensitive exact duplicate");
        check(!MemoryDeduplicator.isDuplicate(existing, "concise answers"), "partial fact is not discarded");
        check(MemoryDeduplicator.isDuplicate(existing, "answers concise prefers"), "same fact with reordered words");
        check(!MemoryDeduplicator.isDuplicate(existing, "Project: garden redesign with native plants"), "new detail is retained");
        check(!MemoryDeduplicator.isDuplicate(existing, "Lives in Oslo"), "distinct fact");
        check(MemoryDeduplicator.isDuplicate(existing, "  "), "empty memory rejected");
    }

    private static void tokenBudgeting() throws Exception {
        check(TokenEstimator.estimate("hello world") > 0, "token estimate");
        String oversized = repeated("a", 3000) + " final question";
        String tail = TokenEstimator.limitTail(oversized, 32);
        check(tail.endsWith("final question"), "latest message tail preserved");
        ApiConfig config = new ApiConfig();
        config.systemPrompt = "Be helpful.";
        config.contextWindow = 512;
        config.maxTokens = 256;
        List<ChatMessage> history = new ArrayList<>();
        history.add(new ChatMessage("user", repeated("old context ", 300)));
        history.add(new ChatMessage("assistant", repeated("old answer ", 300)));
        history.add(new ChatMessage("user", "What did I say last week?"));
        JSONArray built = ContextBuilder.build(config, repeated("memory ", 2000), repeated("summary ", 1000), history);
        check("system".equals(built.getJSONObject(0).getString("role")), "system prompt retained");
        check("What did I say last week?".equals(built.getJSONObject(built.length() - 1).getString("content")),
                "latest user request retained");
        check(built.length() <= 2, "older history trimmed when context is tight");
    }

    private static void providerUrlPolicy() {
        ProviderUrlPolicy.validate("https://api.example.com/v1");
        ProviderUrlPolicy.validate("http://localhost:11434/v1");
        ProviderUrlPolicy.validate("http://127.0.0.1:8080/v1");
        ProviderUrlPolicy.validate("http://192.168.1.20:11434/v1");
        ProviderUrlPolicy.validate("http://10.0.0.5:8000/v1");
        ProviderUrlPolicy.validate("http://172.20.1.2:8000/v1");
        expectInvalid("http://api.example.com/v1");
        expectInvalid("http://8.8.8.8/v1");
        expectInvalid("ftp://localhost/v1");
        expectInvalid("https://user:pass@example.com/v1");
    }

    private static void expectInvalid(String url) {
        boolean rejected = false;
        try { ProviderUrlPolicy.validate(url); } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, "unsafe URL rejected: " + url);
    }

    private static String repeated(String value, int count) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError("Failed: " + name);
    }
}
