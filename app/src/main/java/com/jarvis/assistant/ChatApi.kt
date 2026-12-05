package com.jarvis.assistant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Backend adapter. Provider credentials must remain on the server, never in the APK.
 * Contract: POST {baseUrl}/chat with message, role-tagged history and web-search preference.
 */
object ChatApi {
    suspend fun send(
        baseUrl: String,
        message: String,
        webSearch: Boolean = false,
        history: List<ChatMessage> = emptyList()
    ): String = withContext(Dispatchers.IO) {
        require(baseUrl.startsWith("https://", ignoreCase = true)) {
            "Configure a trusted HTTPS JARVIS_API_BASE_URL before connecting."
        }
        val endpointUrl = URL(baseUrl.trimEnd('/') + "/chat")
        require(endpointUrl.host.isNotBlank() && endpointUrl.userInfo == null) {
            "The JARVIS server address is invalid."
        }

        val connection = (endpointUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = false
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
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
            messages.put(JSONObject().put("role", "user").put("content", message.take(8_000)))
            val payload = JSONObject()
                .put("message", message.take(8_000))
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
                while (output.length <= MAX_RESPONSE_CHARS) {
                    val count = reader.read(buffer, 0, minOf(buffer.size, MAX_RESPONSE_CHARS + 1 - output.length))
                    if (count < 0) break
                    output.append(buffer, 0, count)
                }
                check(output.length <= MAX_RESPONSE_CHARS) { "The JARVIS server response was too large." }
                output.toString()
            }.orEmpty()

            check(status in 200..299) {
                val serverError = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    ?.take(240)?.takeIf { it.isNotBlank() }
                serverError ?: "JARVIS server returned HTTP $status."
            }
            val reply = JSONObject(body).optString("reply").trim()
            check(reply.isNotEmpty()) { "The JARVIS server returned an empty reply." }
            reply
        } finally {
            connection.disconnect()
        }
    }

    private const val MAX_RESPONSE_CHARS = 64 * 1024
}
