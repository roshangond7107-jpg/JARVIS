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
object ChatApi {
    private val executor = Executors.newSingleThreadExecutor()

    fun send(
        baseUrl: String,
        message: String,
        webSearch: Boolean = false,
        bearerToken: String,
        history: List<ChatMessage> = emptyList(),
        onResult: (Result<String>) -> Unit
    ) {
        executor.execute {
            val result = runCatching {
                require(baseUrl.startsWith("https://")) {
                    "Configure a trusted HTTPS JARVIS_API_BASE_URL before connecting."
                }
                require(bearerToken.isNotBlank()) { "Save your JARVIS backend access token in Settings." }
                val endpoint = baseUrl.trimEnd('/') + "/chat"
                val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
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
                    val reply = JSONObject(body).optString("reply").trim()
                    check(reply.isNotEmpty()) { "The JARVIS server returned an empty reply." }
                    reply
                } finally {
                    connection.disconnect()
                }
            }
            onResult(result)
        }
    }
}
