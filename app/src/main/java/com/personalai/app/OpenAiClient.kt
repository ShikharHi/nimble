package com.personalai.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Small synchronous OpenAI-compatible client used for provider connection checks and
 * durable background memory extraction. Normal chat execution belongs to AgentRuntime.
 */
class OpenAiClient {
    fun complete(config: ApiConfig, messages: JSONArray): String {
        ProviderUrlPolicy.validate(config.baseUrl)
        require(!config.model.isNullOrBlank()) { "Enter a model ID." }
        val base = config.baseUrl!!.trim().trimEnd('/')
        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            val timeout = config.timeoutSeconds.coerceIn(5, 300) * 1000
            connection.connectTimeout = timeout
            connection.readTimeout = timeout
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            config.token?.takeIf { it.isNotBlank() }?.let {
                connection.setRequestProperty("Authorization", "Bearer ${it.trim()}")
            }
            applyCustomHeaders(connection, config.headers)
            val body = ChatRequestBuilder.build(config, messages, false).toString().toByteArray(StandardCharsets.UTF_8)
            connection.setFixedLengthStreamingMode(body.size)
            connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            if (status !in 200..299) throw IllegalStateException(errorMessage(connection, status))
            val response = read(connection.inputStream)
            val choices = JSONObject(response).optJSONArray("choices")
                ?: throw IllegalStateException("The provider returned no response.")
            require(choices.length() > 0) { "The provider returned no response." }
            val message = choices.getJSONObject(0).optJSONObject("message")
            val content = message?.optString("content", "").orEmpty()
            require(content.isNotBlank()) { "The provider returned an empty response." }
            return content
        } catch (error: java.net.SocketTimeoutException) {
            throw IllegalStateException("The request timed out. Check the provider and timeout setting, then retry.", error)
        } catch (error: java.net.UnknownHostException) {
            throw IllegalStateException("Could not reach the provider. Check the API URL and network connection.", error)
        } finally {
            connection.disconnect()
        }
    }

    private fun applyCustomHeaders(connection: HttpURLConnection, raw: String?) {
        if (raw.isNullOrBlank()) return
        val headers = linkedMapOf<String, String>()
        if (raw.trimStart().startsWith("{")) {
            val json = JSONObject(raw)
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                headers[key] = json.get(key).toString()
            }
        } else {
            raw.split(Regex("\\r?\\n")).filter { it.isNotBlank() }.forEach { line ->
                val separator = line.indexOf(':')
                require(separator > 0) { "Invalid custom header. Use Name: value on each line." }
                headers[line.substring(0, separator).trim()] = line.substring(separator + 1).trim()
            }
        }
        headers.forEach { (name, value) ->
            require(name.matches(Regex("[!#$%&'*+.^_`|~0-9A-Za-z-]+")) && !value.contains('\r') && !value.contains('\n')) {
                "Invalid custom header name or value."
            }
            if (name.equals("authorization", true)) return@forEach
            require(name.lowercase(Locale.ROOT) !in MANAGED_HEADERS) {
                "The '$name' header is managed by the app and cannot be overridden."
            }
            connection.setRequestProperty(name, value)
        }
    }

    private fun errorMessage(connection: HttpURLConnection, status: Int): String {
        var body = ""
        try {
            val stream = if (status >= 400) connection.errorStream else connection.inputStream
            if (stream != null) body = read(stream)
            val error = JSONObject(body).optJSONObject("error")
            if (!error?.optString("message").isNullOrBlank()) body = error!!.optString("message")
        } catch (_: Exception) { }
        val hint = when (status) {
            300, 301, 302, 303, 304, 307, 308 ->
                "The provider redirected this request. Redirects are disabled for security; enter the final API URL."
            401 -> "Check the API token (HTTP 401)."
            403 -> "The provider denied this request (HTTP 403)."
            404 -> "Check the base URL and model ID (HTTP 404)."
            429 -> "Rate limit reached. Wait briefly and retry (HTTP 429)."
            else -> "Provider returned HTTP $status."
        }
        return if (body.isBlank()) hint else "$hint\n$body"
    }

    private fun read(stream: InputStream): String =
        BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { reader ->
            val out = StringBuilder()
            val buffer = CharArray(8192)
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                out.append(buffer, 0, count)
                require(out.length <= 8 * 1024 * 1024) { "The provider response is too large." }
            }
            out.toString()
        }

    companion object {
        private val MANAGED_HEADERS = setOf("host", "content-length", "transfer-encoding", "connection",
            "content-type", "accept", "proxy-authorization", "proxy-connection", "cookie", "cookie2",
            "expect", "upgrade", "te")
    }
}
