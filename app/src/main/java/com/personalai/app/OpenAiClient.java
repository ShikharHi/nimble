package com.personalai.app;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class OpenAiClient {
    interface Listener {
        void onText(String text);
        void onComplete();
        void onError(String message);
    }
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile HttpURLConnection active;
    private volatile boolean cancelled;

    void stream(ApiConfig config, JSONArray messages, Listener listener) {
        cancelled = false;
        executor.execute(() -> {
            try {
                if (!config.streaming) {
                    String response = complete(config, messages);
                    if (!cancelled) {
                        main.post(() -> {
                            listener.onText(response);
                            listener.onComplete();
                        });
                    }
                    return;
                }
                HttpURLConnection connection = open(config, messages, true);
                active = connection;
                int status = connection.getResponseCode();
                if (status < 200 || status >= 300) {
                    String message = errorMessage(connection, status);
                    disconnect(connection);
                    postError(listener, message);
                    return;
                }
                StringBuilder pending = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while (!cancelled && (line = reader.readLine()) != null) {
                        if (line.isEmpty()) {
                            dispatchEvent(pending.toString(), listener);
                            pending.setLength(0);
                        } else if (line.startsWith("data:")) {
                            if (pending.length() > 0) pending.append('\n');
                            pending.append(line.substring(5).trim());
                        }
                    }
                    if (pending.length() > 0 && !cancelled) dispatchEvent(pending.toString(), listener);
                } finally {
                    disconnect(connection);
                    active = null;
                }
                if (!cancelled) main.post(listener::onComplete);
            } catch (Exception e) {
                if (!cancelled) postError(listener, readableError(e));
            }
        });
    }

    String complete(ApiConfig config, JSONArray messages) throws Exception {
        HttpURLConnection connection = open(config, messages, false);
        active = connection;
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) throw new IllegalStateException(errorMessage(connection, status));
            String body = read(connection.getInputStream());
            if (cancelled) throw new java.io.InterruptedIOException("Request cancelled.");
            JSONObject result = new JSONObject(body);
            JSONArray choices = result.optJSONArray("choices");
            if (choices == null || choices.length() == 0) throw new IllegalStateException("The provider returned no response.");
            JSONObject message = choices.getJSONObject(0).optJSONObject("message");
            String content = message == null ? "" : message.optString("content", "");
            if (content.trim().isEmpty()) throw new IllegalStateException("The provider returned an empty response.");
            return content;
        } finally {
            disconnect(connection);
            if (active == connection) active = null;
        }
    }

    void cancel() {
        cancelled = true;
        HttpURLConnection connection = active;
        if (connection != null) connection.disconnect();
    }

    private HttpURLConnection open(ApiConfig config, JSONArray messages, boolean stream) throws Exception {
        if (config.baseUrl == null || config.baseUrl.trim().isEmpty()) throw new IllegalArgumentException("Enter an API base URL.");
        if (config.model == null || config.model.trim().isEmpty()) throw new IllegalArgumentException("Enter a model ID.");
        String base = config.baseUrl.trim().replaceAll("/+$", "");
        String endpoint = base.endsWith("/chat/completions") ? base : base + "/chat/completions";
        URL url = new URL(endpoint);
        if (!"https".equalsIgnoreCase(url.getProtocol()) && !"http".equalsIgnoreCase(url.getProtocol())) {
            throw new IllegalArgumentException("The API URL must use HTTP or HTTPS.");
        }
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("POST");
        int timeout = Math.max(5, Math.min(config.timeoutSeconds, 300)) * 1000;
        connection.setConnectTimeout(timeout);
        connection.setReadTimeout(timeout);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Accept", stream ? "text/event-stream" : "application/json");
        if (config.token != null && !config.token.trim().isEmpty()) {
            connection.setRequestProperty("Authorization", "Bearer " + config.token.trim());
        }
        if (config.headers != null) {
            for (String header : config.headers.split("\\r?\\n")) {
                int colon = header.indexOf(':');
                if (colon > 0) connection.setRequestProperty(header.substring(0, colon).trim(), header.substring(colon + 1).trim());
            }
        }
        JSONObject request = ChatRequestBuilder.build(config, messages, stream);
        byte[] bytes = request.toString().getBytes(StandardCharsets.UTF_8);
        connection.setFixedLengthStreamingMode(bytes.length);
        try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
        return connection;
    }

    private void dispatchEvent(String data, Listener listener) {
        try {
            String text = SseParser.content(data);
            if (text != null) main.post(() -> listener.onText(text));
        } catch (Exception e) {
            if (!data.trim().isEmpty()) postError(listener, "The provider sent an unreadable streaming response.");
            cancelled = true;
        }
    }

    private String errorMessage(HttpURLConnection connection, int status) {
        String body = "";
        try {
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            if (stream != null) body = read(stream);
            JSONObject json = new JSONObject(body);
            JSONObject error = json.optJSONObject("error");
            if (error != null && !error.optString("message").isEmpty()) body = error.optString("message");
        } catch (Exception ignored) {}
        String hint;
        switch (status) {
            case 401: hint = "Check the API token (HTTP 401)."; break;
            case 403: hint = "The provider denied this request (HTTP 403)."; break;
            case 404: hint = "Check the base URL and model ID (HTTP 404)."; break;
            case 429: hint = "Rate limit reached. Wait briefly and retry (HTTP 429)."; break;
            default: hint = "Provider returned HTTP " + status + ".";
        }
        return body.isEmpty() ? hint : hint + "\n" + body;
    }

    private String readableError(Exception e) {
        if (e instanceof java.net.SocketTimeoutException) return "The request timed out. Check the provider and timeout setting, then retry.";
        if (e instanceof java.net.UnknownHostException || e instanceof java.net.ConnectException)
            return "Could not reach the provider. Check the API URL and network connection.";
        String message = e.getMessage();
        return message == null || message.trim().isEmpty() ? "The provider request failed." : message;
    }

    private String read(InputStream stream) throws Exception {
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) text.append(line).append('\n');
        }
        return text.toString();
    }
    private void postError(Listener listener, String message) { main.post(() -> listener.onError(message)); }
    private void disconnect(HttpURLConnection connection) { if (connection != null) connection.disconnect(); }
}
