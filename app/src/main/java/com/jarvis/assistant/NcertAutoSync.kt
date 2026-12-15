package com.jarvis.assistant

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Automatically builds a private, searchable Class XI NCERT library from official NCERT PDFs.
 * Downloads only over an unmetered connection, extracts/indexes locally, and never uploads books.
 */
object NcertAutoSync {
    private data class Chapter(val code: String, val subject: String, val title: String)

    private val chapters = listOf(
        Chapter("kebo101", "Biology", "The Living World"),
        Chapter("kebo102", "Biology", "Biological Classification"),
        Chapter("kebo103", "Biology", "Plant Kingdom"),
        Chapter("kebo104", "Biology", "Animal Kingdom"),
        Chapter("kebo105", "Biology", "Morphology of Flowering Plants"),
        Chapter("kebo106", "Biology", "Anatomy of Flowering Plants"),
        Chapter("kebo107", "Biology", "Structural Organisation in Animals"),
        Chapter("kebo108", "Biology", "Cell: The Unit of Life"),
        Chapter("kebo109", "Biology", "Biomolecules"),
        Chapter("kebo110", "Biology", "Cell Cycle and Cell Division"),
        Chapter("kebo111", "Biology", "Photosynthesis in Higher Plants"),
        Chapter("kebo112", "Biology", "Respiration in Plants"),
        Chapter("kebo113", "Biology", "Plant Growth and Development"),
        Chapter("kebo114", "Biology", "Breathing and Exchange of Gases"),
        Chapter("kebo115", "Biology", "Body Fluids and Circulation"),
        Chapter("kebo116", "Biology", "Excretory Products and Their Elimination"),
        Chapter("kebo117", "Biology", "Locomotion and Movement"),
        Chapter("kebo118", "Biology", "Neural Control and Coordination"),
        Chapter("kebo119", "Biology", "Chemical Coordination and Integration"),
        Chapter("keph101", "Physics", "Units and Measurement"),
        Chapter("keph102", "Physics", "Motion in a Straight Line"),
        Chapter("keph103", "Physics", "Motion in a Plane"),
        Chapter("keph104", "Physics", "Laws of Motion"),
        Chapter("keph105", "Physics", "Work, Energy and Power"),
        Chapter("keph106", "Physics", "Systems of Particles and Rotational Motion"),
        Chapter("keph107", "Physics", "Gravitation"),
        Chapter("keph201", "Physics", "Mechanical Properties of Solids"),
        Chapter("keph202", "Physics", "Mechanical Properties of Fluids"),
        Chapter("keph203", "Physics", "Thermal Properties of Matter"),
        Chapter("keph204", "Physics", "Thermodynamics"),
        Chapter("keph205", "Physics", "Kinetic Theory"),
        Chapter("keph206", "Physics", "Oscillations"),
        Chapter("keph207", "Physics", "Waves")
    )

    fun syncClass11(
        context: Context,
        coordinator: OfflineLearningCoordinator,
        onStatus: (String) -> Unit
    ) {
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivity.activeNetwork
        val capabilities = network?.let(connectivity::getNetworkCapabilities)
        val unmetered = capabilities != null &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        if (!unmetered) {
            onStatus("NCERT · WAITING FOR WI-FI")
            return
        }

        val prefs = context.getSharedPreferences("jarvis_ncert_sync", Context.MODE_PRIVATE)
        val knownSources = coordinator.learnedSourceIds().toSet()
        val errors = mutableListOf<String>()
        chapters.forEachIndexed { index, chapter ->
            val key = "done_2026_27_${chapter.code}"
            if (prefs.getBoolean(key, false) || "ncert-class11-2026-27-${chapter.code}" in knownSources) {
                prefs.edit().putBoolean(key, true).apply()
                return@forEachIndexed
            }
            onStatus("NCERT SYNC · ${index + 1}/${chapters.size} · ${chapter.title}")
            try {
                val bytes = download(chapter.code)
                LocalStudyArchiveImporter.importOfficialPdf(
                    context, chapter.code, chapter.subject, chapter.title, bytes, coordinator
                )
                prefs.edit().putBoolean(key, true).apply()
            } catch (error: Exception) {
                errors += "${chapter.code}: ${error.message ?: "download failed"}"
            }
        }
        val done = prefs.all.keys.count { it.startsWith("done_2026_27_") }
        onStatus(if (errors.isEmpty() && done == chapters.size) {
            "NCERT READY · $done/${chapters.size} CLASS XI CHAPTERS"
        } else {
            "NCERT PARTIAL · $done/${chapters.size} CHAPTERS · WILL RETRY"
        })
    }

    private fun download(code: String): ByteArray {
        val url = URL("https://ncert.nic.in/textbook/pdf/$code.pdf")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 25_000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "JARVIS-NCERT-Reader/1.0 (personal study)")
            setRequestProperty("Accept", "application/pdf")
        }
        try {
            require(connection.url.host == "ncert.nic.in" && connection.url.protocol == "https") {
                "Only the official NCERT HTTPS host is allowed."
            }
            val status = connection.responseCode
            require(status in 200..299) { "NCERT returned HTTP $status." }
            val type = connection.contentType.orEmpty().lowercase()
            require(type.contains("pdf") || type.contains("octet-stream")) {
                "NCERT response was not a PDF."
            }
            require(connection.contentLengthLong <= 30L * 1024 * 1024) {
                "PDF exceeds the 30 MB safety limit."
            }
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(output.size().toLong() + count <= 30L * 1024 * 1024) {
                        "PDF exceeds the 30 MB safety limit."
                    }
                    output.write(buffer, 0, count)
                }
            }
            val bytes = output.toByteArray()
            require(bytes.size > 5 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte()) {
                "NCERT did not return a valid PDF."
            }
            return bytes
        } finally {
            connection.disconnect()
        }
    }
}
