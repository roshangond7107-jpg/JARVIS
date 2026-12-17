package com.jarvis.assistant

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

/**
 * Small backend adapter. The app sends the current message and bounded recent history
 * to a trusted HTTPS endpoint; provider credentials must live on that server, never in the APK.
 *
 * Contract: POST {baseUrl}/chat with the latest message, recent role-tagged history, and web-search preference.
 * Backends may use "messages" for context; "message" remains for compatibility.
 */
data class ChatSource(val title: String, val url: String)
data class ChatApiResponse(val reply: String, val provider: String, val fallback: Boolean, val intent: String, val skill: String, val skillAvailable: Boolean, val requiresConfirmation: Boolean, val sources: List<ChatSource>)

object ChatApi {
    private val executor = Executors.newSingleThreadExecutor()

    fun validateBaseUrl(baseUrl: String): String {
        val parsed = java.net.URI(baseUrl.trim())
        require(parsed.scheme.equals("https", ignoreCase = true) &&
            !parsed.host.isNullOrBlank() && parsed.userInfo == null &&
            parsed.query == null && parsed.fragment == null) {
            "Enter a valid HTTPS server URL without credentials, query, or fragment."
        }
        return parsed.toASCIIString().trimEnd('/')
    }

    fun send(
        baseUrl: String,
        message: String,
        webSearch: Boolean = false,
        languageMode: String = "AUTO",
        conversationMode: String = "NORMAL",
        bearerToken: String,
        history: List<ChatMessage> = emptyList(),
        memoryContext: String = "",
        onResult: (Result<ChatApiResponse>) -> Unit
    ) {
        executor.execute {
            val result = runCatching {
                val normalizedBaseUrl = validateBaseUrl(baseUrl)
                require(bearerToken.isNotBlank()) { "Save your JARVIS backend access token in Settings." }
                val endpoint = normalizedBaseUrl + "/chat"
                val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 70_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }

                try {
                    val messages = org.json.JSONArray()
                    history.takeLast(20).forEach { item ->
                        messages.put(
                            JSONObject()
                                .put("role", if (item.fromUser) "user" else "assistant")
                                .put("content", item.text.take(8_000))
                        )
                    }
                    messages.put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", message.take(8_000))
                    )
                    val payload = JSONObject()
                        .put("message", message)
                        .put("messages", messages)
                        .put("webSearch", webSearch)
                        .put("languageMode", languageMode)
                        .put("conversationMode", conversationMode)
                        .put("memoryContext", memoryContext.take(8_000))
                        .toString()
                    connection.outputStream.use { output ->
                        output.write(payload.toByteArray(StandardCharsets.UTF_8))
                    }
                    val status = connection.responseCode
                    val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                    val body = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { reader ->
                        val buffer = CharArray(8_192)
                        val output = StringBuilder()
                        while (output.length <= 64 * 1024) {
                            val count = reader.read(buffer, 0, minOf(buffer.size, 64 * 1024 + 1 - output.length))
                            if (count < 0) break
                            output.append(buffer, 0, count)
                        }
                        check(output.length <= 64 * 1024) { "The JARVIS server response was too large." }
                        output.toString()
                    }.orEmpty()
                    if (status !in 200..299) {
                        val detail = when (status) {
                            401, 403 -> "The JARVIS server rejected its credentials or access policy."
                            404 -> "The JARVIS /chat endpoint was not found. Check the server URL."
                            408, 504 -> "The JARVIS server timed out. Please try again."
                            429 -> "JARVIS is receiving too many requests. Wait a moment and retry."
                            in 500..599 -> "The JARVIS server is temporarily unavailable. Please try again later."
                            else -> "JARVIS server returned HTTP $status."
                        }
                        error(detail)
                    }
                    val response = JSONObject(body)
                    val reply = response.optString("reply").trim()
                    check(reply.isNotEmpty()) { "The JARVIS server returned an empty reply." }
                    val provider = response.optString("provider", "unknown").lowercase()
                    check(provider == "cloud" || provider == "local") {
                        "The JARVIS server returned an unknown AI provider."
                    }
                    val sourcesJson = response.optJSONArray("sources")
                    val sources = buildList {
                        if (sourcesJson != null) {
                            for (index in 0 until minOf(sourcesJson.length(), 12)) {
                                val item = sourcesJson.optJSONObject(index) ?: continue
                                val title = item.optString("title").trim().take(200)
                                val sourceUrl = item.optString("url").trim()
                                val parsed = runCatching { java.net.URI(sourceUrl) }.getOrNull()
                                if (title.isNotBlank() && parsed?.scheme.equals("https", ignoreCase = true) &&
                                    !parsed?.host.isNullOrBlank() && parsed?.userInfo == null) {
                                    add(ChatSource(title, parsed.toASCIIString()))
                                }
                            }
                        }
                    }
                    ChatApiResponse(
                        reply = reply,
                        provider = provider,
                        fallback = response.optBoolean("fallback", false),
                        intent = response.optString("intent", "conversation").take(40),
                        skill = response.optString("skill", response.optString("intent", "conversation"))
                            .take(40).lowercase(),
                        skillAvailable = response.optBoolean("skillAvailable", true),
                        requiresConfirmation = response.optBoolean("requiresConfirmation", false),
                        sources = sources
                    )
                } finally {
                    connection.disconnect()
                }
            }
            onResult(result)
        }
    }

    fun checkConnection(
        baseUrl: String,
        bearerToken: String,
        onResult: (Result<String>) -> Unit
    ) {
        executor.execute {
            val result = runCatching {
                val normalizedBaseUrl = validateBaseUrl(baseUrl)
                require(bearerToken.isNotBlank()) { "Enter the backend access token to test the connection." }
                val endpoint = normalizedBaseUrl + "/health/auth"
                val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 12_000
                    readTimeout = 12_000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
                try {
                    val status = connection.responseCode
                    val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                        ?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText().take(8_192) }.orEmpty()
                    if (status !in 200..299) {
                        error(when (status) {
                            401, 403 -> "The server rejected this access token."
                            404 -> "Connection test endpoint not found. Update the JARVIS backend."
                            429 -> "Too many connection attempts. Wait and retry."
                            503 -> "The server is reachable, but its AI provider is not configured."
                            in 500..599 -> "The backend is temporarily unavailable (HTTP $status)."
                            else -> "Backend returned HTTP $status."
                        })
                    }
                    val json = JSONObject(body)
                    check(json.optBoolean("ok") && json.optBoolean("configured")) {
                        "The server responded, but its AI provider is not configured."
                    }
                    "Secure connection verified. JARVIS backend and AI provider are configured."
                } finally {
                    connection.disconnect()
                }
            }
            onResult(result)
        }
    }
}
