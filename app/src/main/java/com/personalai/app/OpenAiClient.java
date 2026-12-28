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
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class OpenAiClient {
    public interface Listener {
        void onText(String text);
        void onComplete();
        void onError(String message);
    }

    private static final Set<String> MANAGED_HEADERS = new HashSet<>(Arrays.asList(
            "host", "content-length", "transfer-encoding", "connection",
            "content-type", "accept", "proxy-authorization", "proxy-connection",
            "cookie", "cookie2", "expect", "upgrade", "te"));
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(r -> {
        Thread thread = new Thread(r, "personal-ai-http");
        thread.setDaemon(true);
        return thread;
    });
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<Request> requests = ConcurrentHashMap.newKeySet();

    public void stream(ApiConfig config, JSONArray messages, Listener listener) {
        Request request = new Request();
        requests.add(request);
        EXECUTOR.execute(() -> {
            try {
                if (!config.streaming) {
                    String response = complete(config, messages, request);
                    if (!request.cancelled && request.finish()) {
                        main.post(() -> { if (!request.cancelled) listener.onText(response); });
                        main.post(() -> { if (!request.cancelled) listener.onComplete(); });
                    }
                    return;
                }

                HttpURLConnection connection = open(config, messages, true, request);
                int status = connection.getResponseCode();
                if (status < 200 || status >= 300) {
                    String message = errorMessage(connection, status);
                    fail(request, listener, message);
                    return;
                }

                StringBuilder pending = new StringBuilder();
                boolean receivedDone = false;
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while (!request.cancelled && (line = reader.readLine()) != null) {
                        if (line.isEmpty()) {
                            if (dispatchEvent(pending.toString(), request, listener)) {
                                receivedDone = true;
                                break;
                            }
                            pending.setLength(0);
                        } else if (line.startsWith("data:")) {
                            if (pending.length() > 0) pending.append('\n');
                            pending.append(line.substring(5).trim());
                        }
                    }
                    if (!receivedDone && pending.length() > 0 && !request.cancelled) {
                        receivedDone = dispatchEvent(pending.toString(), request, listener);
                    }
                }

                if (request.cancelled) return;
                if (!receivedDone) {
                    fail(request, listener, "The provider closed the stream before sending its completion marker.");
                    return;
                }
                if (request.finish()) main.post(() -> { if (!request.cancelled) listener.onComplete(); });
            } catch (Exception e) {
                if (!request.cancelled) fail(request, listener, readableError(e));
            } finally {
                request.disconnect();
                requests.remove(request);
            }
        });
    }

    public String complete(ApiConfig config, JSONArray messages) throws Exception {
        Request request = new Request();
        requests.add(request);
        try {
            return complete(config, messages, request);
        } finally {
            request.disconnect();
            requests.remove(request);
        }
    }

    private String complete(ApiConfig config, JSONArray messages, Request request) throws Exception {
        HttpURLConnection connection = open(config, messages, false, request);
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) throw new IllegalStateException(errorMessage(connection, status));
            String body = read(connection.getInputStream());
            if (request.cancelled) throw new java.io.InterruptedIOException("Request cancelled.");
            JSONObject result = new JSONObject(body);
            JSONArray choices = result.optJSONArray("choices");
            if (choices == null || choices.length() == 0) throw new IllegalStateException("The provider returned no response.");
            JSONObject message = choices.getJSONObject(0).optJSONObject("message");
            String content = message == null ? "" : message.optString("content", "");
            if (content.trim().isEmpty()) throw new IllegalStateException("The provider returned an empty response.");
            return content;
        } finally {
            request.disconnect();
        }
    }

    public void cancel() {
        for (Request request : requests) request.cancel();
    }

    private HttpURLConnection open(ApiConfig config, JSONArray messages, boolean stream, Request request) throws Exception {
        ProviderUrlPolicy.validate(config.baseUrl);
        if (config.model == null || config.model.trim().isEmpty()) throw new IllegalArgumentException("Enter a model ID.");
        String base = config.baseUrl.trim().replaceAll("/+$", "");
        String endpoint = base.endsWith("/chat/completions") ? base : base + "/chat/completions";
        URL url = new URL(endpoint);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        request.attach(connection);
        connection.setRequestMethod("POST");
        connection.setInstanceFollowRedirects(false);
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
            for (String header : config.headers.split("\\r?\\n", -1)) {
                if (header.trim().isEmpty()) continue;
                int colon = header.indexOf(':');
                if (colon <= 0) {
                    throw new IllegalArgumentException("Invalid custom header. Use Name: value on each line.");
                }
                String name = header.substring(0, colon).trim();
                String value = header.substring(colon + 1).trim();
                if (!name.matches("[!#$%&'*+.^_|~0-9A-Za-z-]+")
                        || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) {
                    throw new IllegalArgumentException("Invalid custom header name or value.");
                }
                // The API token is the sole source of Authorization; ignore attempted overrides.
                if ("authorization".equalsIgnoreCase(name)) continue;
                if (MANAGED_HEADERS.contains(name.toLowerCase(Locale.ROOT))) {
                    throw new IllegalArgumentException("The '" + name + "' header is managed by the app and cannot be overridden.");
                }
                connection.setRequestProperty(name, value);
            }
        }
        JSONObject body = ChatRequestBuilder.build(config, messages, stream);
        byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
        connection.setFixedLengthStreamingMode(bytes.length);
        try (OutputStream out = connection.getOutputStream()) {
            if (request.cancelled) throw new java.io.InterruptedIOException("Request cancelled.");
            out.write(bytes);
        }
        if (request.cancelled) throw new java.io.InterruptedIOException("Request cancelled.");
        return connection;
    }

    private boolean dispatchEvent(String data, Request request, Listener listener) {
        String payload = data == null ? "" : data.trim();
        if (payload.isEmpty()) return false;
        if ("[DONE]".equals(payload)) return true;
        try {
            String text = SseParser.content(payload);
            if (text != null && !request.cancelled) main.post(() -> {
                if (!request.cancelled) listener.onText(text);
            });
            return false;
        } catch (Exception e) {
            fail(request, listener, "The provider sent an unreadable streaming response.");
            request.disconnect();
            return false;
        }
    }

    private void fail(Request request, Listener listener, String message) {
        if (request.finish()) main.post(() -> { if (!request.cancelled) listener.onError(message); });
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
            case 300: case 301: case 302: case 303: case 304: case 307: case 308:
                hint = "The provider redirected this request. Redirects are disabled for security; enter the final API URL."; break;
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

    private static final class Request {
        volatile boolean cancelled;
        private volatile HttpURLConnection connection;
        private final AtomicBoolean terminal = new AtomicBoolean(false);

        void attach(HttpURLConnection value) {
            connection = value;
            if (cancelled) value.disconnect();
        }
        void disconnect() {
            HttpURLConnection value = connection;
            connection = null;
            if (value != null) value.disconnect();
        }
        void cancel() {
            cancelled = true;
            disconnect();
        }
        boolean finish() {
            return terminal.compareAndSet(false, true);
        }
    }
}
