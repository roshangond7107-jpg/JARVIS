package com.jarvis.assistant

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

/**
 * Small backend adapter. The app sends only the user's message to a trusted
 * HTTPS endpoint; provider credentials must live on that server, never in the APK.
 *
 * Contract: POST {baseUrl}/chat with {"message":"...","webSearch":false} and receive {"reply":"..."}.
 */
object ChatApi {
    private val executor = Executors.newSingleThreadExecutor()

    fun send(baseUrl: String, message: String, webSearch: Boolean = false, onResult: (Result<String>) -> Unit) {
        executor.execute {
            val result = runCatching {
                require(baseUrl.startsWith("https://")) {
                    "Configure a trusted HTTPS JARVIS_API_BASE_URL before connecting."
                }
                val endpoint = baseUrl.trimEnd('/') + "/chat"
                val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }

                try {
                    val payload = JSONObject()
                        .put("message", message)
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
                    check(status in 200..299) { "JARVIS server returned HTTP $status." }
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
