package com.jarvis.assistant

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Automatically builds a private, searchable Class XI NCERT library from official NCERT PDFs.
 * Downloads only over an unmetered connection, extracts/indexes locally, and never uploads books.
 */
object NcertAutoSync {
    private data class Chapter(val code: String, val subject: String, val title: String, val classLevel: Int = if (code.startsWith("le")) 12 else 11)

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
        Chapter("keph207", "Physics", "Waves"),
        Chapter("kech101", "Chemistry", "Some Basic Concepts of Chemistry"),
        Chapter("kech102", "Chemistry", "Structure of Atom"),
        Chapter("kech103", "Chemistry", "Classification of Elements and Periodicity"),
        Chapter("kech104", "Chemistry", "Chemical Bonding and Molecular Structure"),
        Chapter("kech105", "Chemistry", "States of Matter"),
        Chapter("kech106", "Chemistry", "Thermodynamics"),
        Chapter("kech107", "Chemistry", "Equilibrium"),
        Chapter("kech108", "Chemistry", "Redox Reactions"),
        Chapter("kech109", "Chemistry", "Hydrogen"),
        Chapter("kech110", "Chemistry", "The s-Block Elements"),
        Chapter("kech111", "Chemistry", "The p-Block Elements"),
        Chapter("kech112", "Chemistry", "Organic Chemistry: Basic Principles and Techniques"),
        Chapter("kech113", "Chemistry", "Hydrocarbons"),
        Chapter("kech114", "Chemistry", "Environmental Chemistry"),
        Chapter("lebo101", "Biology", "Reproduction in Organisms"),
        Chapter("lebo102", "Biology", "Sexual Reproduction in Flowering Plants"),
        Chapter("lebo103", "Biology", "Human Reproduction"),
        Chapter("lebo104", "Biology", "Reproductive Health"),
        Chapter("lebo105", "Biology", "Principles of Inheritance and Variation"),
        Chapter("lebo106", "Biology", "Molecular Basis of Inheritance"),
        Chapter("lebo107", "Biology", "Evolution"),
        Chapter("lebo108", "Biology", "Human Health and Disease"),
        Chapter("lebo109", "Biology", "Strategies for Enhancement in Food Production"),
        Chapter("lebo110", "Biology", "Microbes in Human Welfare"),
        Chapter("lebo111", "Biology", "Biotechnology: Principles and Processes"),
        Chapter("lebo112", "Biology", "Biotechnology and Its Applications"),
        Chapter("lebo113", "Biology", "Organisms and Populations"),
        Chapter("lebo114", "Biology", "Ecosystem"),
        Chapter("lebo115", "Biology", "Biodiversity and Conservation"),
        Chapter("lebo116", "Biology", "Environmental Issues"),
        Chapter("leph101", "Physics", "Electric Charges and Fields"),
        Chapter("leph102", "Physics", "Electrostatic Potential and Capacitance"),
        Chapter("leph103", "Physics", "Current Electricity"),
        Chapter("leph104", "Physics", "Moving Charges and Magnetism"),
        Chapter("leph105", "Physics", "Magnetism and Matter"),
        Chapter("leph106", "Physics", "Electromagnetic Induction"),
        Chapter("leph107", "Physics", "Alternating Current"),
        Chapter("leph108", "Physics", "Electromagnetic Waves"),
        Chapter("leph109", "Physics", "Ray Optics and Optical Instruments"),
        Chapter("leph110", "Physics", "Wave Optics"),
        Chapter("leph111", "Physics", "Dual Nature of Radiation and Matter"),
        Chapter("leph112", "Physics", "Atoms"),
        Chapter("leph113", "Physics", "Nuclei"),
        Chapter("leph114", "Physics", "Semiconductor Electronics"),
        Chapter("lech101", "Chemistry", "Solutions"),
        Chapter("lech102", "Chemistry", "Electrochemistry"),
        Chapter("lech103", "Chemistry", "Chemical Kinetics"),
        Chapter("lech104", "Chemistry", "The d- and f-Block Elements"),
        Chapter("lech105", "Chemistry", "Coordination Compounds"),
        Chapter("lech106", "Chemistry", "Haloalkanes and Haloarenes"),
        Chapter("lech107", "Chemistry", "Alcohols, Phenols and Ethers"),
        Chapter("lech108", "Chemistry", "Aldehydes, Ketones and Carboxylic Acids"),
        Chapter("lech109", "Chemistry", "Amines"),
        Chapter("lech110", "Chemistry", "Biomolecules")
    )

    @Synchronized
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
        val known = knownSources.toSet()
        var verified = 0
        var relearned = 0
        chapters.forEachIndexed { index, chapter ->
            val key = "chapter_${chapter.code}"
            val sourceId = "ncert-class${chapter.classLevel}-2026-27-${chapter.code}"
            val lastVerified = prefs.getLong("${key}_verified_at", 0L)
            val checkedRecently = System.currentTimeMillis() - lastVerified < TimeUnit.DAYS.toMillis(7)
            if (sourceId in known && checkedRecently) {
                verified++
                return@forEachIndexed
            }
            onStatus("NCERT CHECK · ${index + 1}/${chapters.size} · ${chapter.title}")
            try {
                val bytes = downloadWithRetry(chapter.code)
                val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
                    .joinToString("") { "%02x".format(it) }
                val oldDigest = prefs.getString("${key}_sha256", null)
                val lastLearned = prefs.getLong("${key}_learned_at", 0L)
                val due = System.currentTimeMillis() - lastLearned >= TimeUnit.DAYS.toMillis(30)
                if (sourceId !in known || digest != oldDigest || due) {
                    val report = LocalStudyArchiveImporter.importOfficialPdf(
                        context, chapter.code, chapter.subject, chapter.title, bytes, coordinator
                    )
                    require(report.completedPasses == OfflineLearningEngine.REQUIRED_PASSES)
                    require(report.storedChunks > 0)
                    require(sourceId in coordinator.learnedSourceIds())
                    prefs.edit()
                        .putString("${key}_sha256", digest)
                        .putLong("${key}_learned_at", System.currentTimeMillis())
                        .putBoolean("done_2026_27_${chapter.code}", true)
                        .apply()
                    relearned++
                }
                prefs.edit().putLong("${key}_verified_at", System.currentTimeMillis()).apply()
                verified++
            } catch (error: Exception) {
                errors += "${chapter.code}: ${error.message ?: "download failed"}"
            }
        }
        val status = if (errors.isEmpty() && verified == chapters.size) {
            "NCERT VERIFIED · $verified/${chapters.size} CHAPTERS · RELEARNED $relearned"
        } else {
            "NCERT PARTIAL · $verified/${chapters.size} VERIFIED · RETRY REQUIRED"
        }
        onStatus(status)
    }

    private fun downloadWithRetry(code: String): ByteArray {
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try { return download(code) } catch (error: Exception) {
                lastError = error
                if (attempt < 2) Thread.sleep(700L * (attempt + 1))
            }
        }
        throw lastError ?: IllegalStateException("NCERT download failed.")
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
