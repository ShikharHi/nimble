package com.personalai.app;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class MockProviderTests {
    private static volatile boolean authorizationReceived;
    private static volatile boolean customHeaderReceived;
    private static volatile String lastModel;

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", MockProviderTests::handle);
        server.createContext("/redirect/chat/completions", exchange -> {
            exchange.getResponseHeaders().add("Location", "/v1/chat/completions");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            testNonStreamingResponse(baseUrl);
            testSseStreaming(baseUrl);
            testTruncatedStream(baseUrl);
            testRateLimit(baseUrl);
            testManagedHeadersRejected(baseUrl);
            testRedirectIsNotFollowed(baseUrl);
            System.out.println("Mock provider integration tests passed.");
        } finally {
            server.stop(0);
        }
    }

    private static void handle(HttpExchange exchange) throws java.io.IOException {
        String body = read(exchange.getRequestBody());
        String model = "";
        boolean stream = false;
        try {
            JSONObject request = new JSONObject(body);
            model = request.optString("model");
            stream = request.optBoolean("stream");
        } catch (Exception ignored) {}
        authorizationReceived = "Bearer mock-token".equals(exchange.getRequestHeaders().getFirst("Authorization"));
        customHeaderReceived = "test-suite".equals(exchange.getRequestHeaders().getFirst("X-Client"));
        lastModel = model;
        exchange.getResponseHeaders().add("Content-Type", stream ? "text/event-stream" : "application/json");
        if ("rate-limited".equals(model)) {
            byte[] data = "{\"error\":{\"message\":\"slow down\"}}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(429, data.length);
            try (OutputStream out = exchange.getResponseBody()) { out.write(data); }
            return;
        }
        if (stream) {
            exchange.sendResponseHeaders(200, 0);
            if ("truncated".equals(model)) {
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write("data: {\"choices\":[{\"delta\":{\"content\":\"partial\"}}]}\n\n".getBytes(StandardCharsets.UTF_8));
                }
                return;
            }
            try (OutputStream out = exchange.getResponseBody()) {
                out.write("data: {\"choices\":[{\"delta\":{\"content\":\"hello\"}}]}\n\n".getBytes(StandardCharsets.UTF_8));
                out.write("data: {\"choices\":[{\"delta\":{\"content\":\" world\"}}]}\n\n".getBytes(StandardCharsets.UTF_8));
                out.write("data: [DONE]\n\n".getBytes(StandardCharsets.UTF_8));
            }
        } else {
            byte[] data = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"mock answer\"}}]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, data.length);
            try (OutputStream out = exchange.getResponseBody()) { out.write(data); }
        }
    }

    private static void testNonStreamingResponse(String baseUrl) throws Exception {
        ApiConfig config = config(baseUrl, false);
        config.headers = "X-Client: test-suite\nAuthorization: Bearer attacker-controlled";
        JSONArray messages = new JSONArray().put(new JSONObject().put("role", "user").put("content", "hello"));
        Capture capture = invoke(config, messages);
        check("mock answer".equals(capture.text), "non-streaming response content");
        check(authorizationReceived, "bearer authorization header");
        check(customHeaderReceived, "custom request header");
        check("test-model".equals(lastModel), "configured model sent");
    }

    private static void testSseStreaming(String baseUrl) throws Exception {
        Capture capture = invoke(config(baseUrl, true),
                new JSONArray().put(new JSONObject().put("role", "user").put("content", "hello")));
        check("hello world".equals(capture.text), "streaming deltas concatenated");
    }

    private static void testTruncatedStream(String baseUrl) throws Exception {
        ApiConfig config = config(baseUrl, true);
        config.model = "truncated";
        Capture capture = invoke(config, new JSONArray().put(new JSONObject().put("role", "user").put("content", "hello")));
        check("partial".equals(capture.text), "partial content retained before truncated EOF");
        check(capture.error != null && capture.error.contains("before sending its completion marker"),
                "truncated stream reported as failure");
    }

    private static void testRateLimit(String baseUrl) throws Exception {
        ApiConfig config = config(baseUrl, true);
        config.model = "rate-limited";
        Capture capture = invoke(config, new JSONArray().put(new JSONObject().put("role", "user").put("content", "hello")));
        check(capture.error != null && capture.error.contains("429") && capture.error.contains("slow down"),
                "HTTP rate limit parsed");
    }

    private static void testManagedHeadersRejected(String baseUrl) throws Exception {
        ApiConfig config = config(baseUrl, false);
        config.headers = "Content-Length: 0";
        Capture capture = invoke(config,
                new JSONArray().put(new JSONObject().put("role", "user").put("content", "hello")));
        check(capture.error != null && capture.error.contains("managed by the app"),
                "transport-managed headers cannot be overridden");
    }

    private static void testRedirectIsNotFollowed(String baseUrl) throws Exception {
        ApiConfig config = config(baseUrl.replace("/v1", "/redirect"), false);
        Capture capture = invoke(config,
                new JSONArray().put(new JSONObject().put("role", "user").put("content", "hello")));
        check(capture.error != null && capture.error.contains("redirected this request"),
                "provider redirects are rejected");
    }

    private static Capture invoke(ApiConfig config, JSONArray messages) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        Capture capture = new Capture();
        new OpenAiClient().stream(config, messages, new OpenAiClient.Listener() {
            @Override public void onText(String value) { capture.text += value; }
            @Override public void onComplete() { done.countDown(); }
            @Override public void onError(String message) { capture.error = message; done.countDown(); }
        });
        check(done.await(10, TimeUnit.SECONDS), "provider request completes before timeout");
        return capture;
    }

    private static ApiConfig config(String baseUrl, boolean streaming) {
        ApiConfig config = new ApiConfig();
        config.baseUrl = baseUrl;
        config.model = "test-model";
        config.token = "mock-token";
        config.headers = "";
        config.timeoutSeconds = 10;
        config.streaming = streaming;
        return config;
    }

    private static String read(InputStream input) throws java.io.IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int count;
        while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError("Failed: " + message);
    }

    private static final class Capture {
        String text = "";
        String error;
    }
}
