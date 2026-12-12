package com.jarvis.assistant

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

/**
 * Small, user-triggered collector for openly accessible Wikipedia summaries.
 * Wikipedia text is CC BY-SA; attribution and the canonical article URL are kept
 * inside the learned text so they remain available in offline search results.
 */
object FreeKnowledgeFetcher {
    data class Article(val title: String, val url: String, val extract: String)

    fun fetchWikipedia(topic: String): Article {
        require(topic.isNotBlank() && topic.length <= 120) { "Enter a topic under 120 characters." }
        val encoded = URLEncoder.encode(topic.trim(), "UTF-8")
        val searchUrl = URL("https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&utf8=1&srlimit=1")
        val searchJson = JSONObject(readHttps(searchUrl))
        val results = searchJson.getJSONObject("query").getJSONArray("search")
        require(results.length() > 0) { "No matching free Wikipedia article was found." }
        val title = results.getJSONObject(0).getString("title")
        val page = URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
        val summaryUrl = URL("https://en.wikipedia.org/api/rest_v1/page/summary/$page")
        val summary = JSONObject(readHttps(summaryUrl))
        val extract = summary.optString("extract").trim()
        require(extract.length >= 120) { "The free source returned too little readable text." }
        val canonical = summary.optJSONObject("content_urls")?.optJSONObject("desktop")?.optString("page")
            ?.takeIf { it.startsWith("https://en.wikipedia.org/") }
            ?: "https://en.wikipedia.org/wiki/$page"
        return Article(title, canonical, extract)
    }

    private fun readHttps(url: URL): String {
        require(url.protocol == "https" && url.host == "en.wikipedia.org") { "Only the approved HTTPS source is allowed." }
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", "JARVISOfflineStudyAssistant/1.0 (educational use)")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            require(code in 200..299) { "Free source returned HTTP $code." }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().take(500_000) }
        } finally {
            connection.disconnect()
        }
    }
}
