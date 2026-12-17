package com.jarvis.assistant

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Imports a user-selected ZIP of NCERT PDFs entirely on-device.
 * PDF bytes are read transiently; extracted text is indexed in the app's private SQLite store.
 * No PDF or extracted chapter is uploaded or added to the APK.
 */
object LocalStudyArchiveImporter {
    data class ImportReport(
        val importedDocuments: Int,
        val storedChunks: Int,
        val generatedCards: Int,
        val skippedEntries: Int,
        val errors: List<String>
    )

    private const val MAX_ARCHIVE_ENTRY_BYTES = 30 * 1024 * 1024
    private const val MAX_ARCHIVE_TOTAL_BYTES = 100 * 1024 * 1024
    private const val MAX_PDF_TEXT_CHARS = 600_000

    private val chapterNames = mapOf(
        "kebo101" to "The Living World",
        "kebo102" to "Biological Classification",
        "kebo103" to "Plant Kingdom",
        "kebo104" to "Animal Kingdom",
        "kebo105" to "Morphology of Flowering Plants",
        "kebo106" to "Anatomy of Flowering Plants",
        "kebo107" to "Structural Organisation in Animals",
        "kebo108" to "Cell: The Unit of Life",
        "kebo109" to "Biomolecules",
        "kebo110" to "Cell Cycle and Cell Division",
        "kebo111" to "Photosynthesis in Higher Plants",
        "kebo112" to "Respiration in Plants",
        "kebo113" to "Plant Growth and Development",
        "kebo114" to "Breathing and Exchange of Gases",
        "kebo115" to "Body Fluids and Circulation",
        "kebo116" to "Excretory Products and Their Elimination",
        "kebo117" to "Locomotion and Movement",
        "kebo118" to "Neural Control and Coordination",
        "kebo119" to "Chemical Coordination and Integration",
        "keph101" to "Units and Measurement",
        "keph102" to "Motion in a Straight Line",
        "keph103" to "Motion in a Plane",
        "keph104" to "Laws of Motion",
        "keph105" to "Work, Energy and Power",
        "keph106" to "Systems of Particles and Rotational Motion",
        "keph107" to "Gravitation",
        "keph109" to "Selected Physics Exercise Answers",
        "keph201" to "Mechanical Properties of Solids",
        "keph202" to "Mechanical Properties of Fluids",
        "keph203" to "Thermal Properties of Matter",
        "keph204" to "Thermodynamics",
        "keph205" to "Kinetic Theory",
        "keph206" to "Oscillations",
        "keph207" to "Waves",
        "keph208" to "Selected Physics Exercise Answers",
        "kech101" to "Some Basic Concepts of Chemistry",
        "kech102" to "Structure of Atom",
        "kech103" to "Classification of Elements and Periodicity",
        "kech104" to "Chemical Bonding and Molecular Structure",
        "kech105" to "States of Matter",
        "kech106" to "Thermodynamics",
        "kech107" to "Equilibrium",
        "kech108" to "Redox Reactions",
        "kech109" to "Hydrogen",
        "kech110" to "The s-Block Elements",
        "kech111" to "The p-Block Elements",
        "kech112" to "Organic Chemistry: Basic Principles and Techniques",
        "kech113" to "Hydrocarbons",
        "kech114" to "Environmental Chemistry",
        "lebo101" to "Reproduction in Organisms",
        "lebo102" to "Sexual Reproduction in Flowering Plants",
        "lebo103" to "Human Reproduction",
        "lebo104" to "Reproductive Health",
        "lebo105" to "Principles of Inheritance and Variation",
        "lebo106" to "Molecular Basis of Inheritance",
        "lebo107" to "Evolution",
        "lebo108" to "Human Health and Disease",
        "lebo109" to "Strategies for Enhancement in Food Production",
        "lebo110" to "Microbes in Human Welfare",
        "lebo111" to "Biotechnology: Principles and Processes",
        "lebo112" to "Biotechnology and Its Applications",
        "lebo113" to "Organisms and Populations",
        "lebo114" to "Ecosystem",
        "lebo115" to "Biodiversity and Conservation",
        "lebo116" to "Environmental Issues",
        "leph101" to "Electric Charges and Fields",
        "leph102" to "Electrostatic Potential and Capacitance",
        "leph103" to "Current Electricity",
        "leph104" to "Moving Charges and Magnetism",
        "leph105" to "Magnetism and Matter",
        "leph106" to "Electromagnetic Induction",
        "leph107" to "Alternating Current",
        "leph108" to "Electromagnetic Waves",
        "leph109" to "Ray Optics and Optical Instruments",
        "leph110" to "Wave Optics",
        "leph111" to "Dual Nature of Radiation and Matter",
        "leph112" to "Atoms",
        "leph113" to "Nuclei",
        "leph114" to "Semiconductor Electronics",
        "lech101" to "Solutions",
        "lech102" to "Electrochemistry",
        "lech103" to "Chemical Kinetics",
        "lech104" to "The d- and f-Block Elements",
        "lech105" to "Coordination Compounds",
        "lech106" to "Haloalkanes and Haloarenes",
        "lech107" to "Alcohols, Phenols and Ethers",
        "lech108" to "Aldehydes, Ketones and Carboxylic Acids",
        "lech109" to "Amines",
        "lech110" to "Biomolecules"
    )

    fun importOfficialPdf(
        context: Context,
        code: String,
        subject: String,
        chapter: String,
        bytes: ByteArray,
        coordinator: OfflineLearningCoordinator
    ): OfflineLearningCoordinator.LearningReport {
        require(code.matches(Regex("(kebo|keph|kech|lebo|leph|lech)\\d{3}"))) { "Invalid NCERT chapter code." }
        require(bytes.size in 1..MAX_ARCHIVE_ENTRY_BYTES) { "NCERT PDF exceeds the 30 MB limit." }
        PDFBoxResourceLoader.init(context.applicationContext)
        val extracted = PDDocument.load(ByteArrayInputStream(bytes)).use { document ->
            require(document.numberOfPages > 0) { "NCERT PDF has no pages." }
            PDFTextStripper().getText(document).take(MAX_PDF_TEXT_CHARS)
        }.trim()
        require(extracted.length >= 500) { "NCERT PDF text extraction was incomplete or unreadable." }
        require(extracted.count { it.isLetter() } >= 200) { "NCERT PDF did not contain enough readable text." }
        val report = coordinator.learnAndRemember(
            sourceId = "ncert-class${if (code.startsWith("le")) 12 else 11}-2026-27-$code",
            subject = subject,
            classLevel = if (code.startsWith("le")) 12 else 11,
            chapter = chapter,
            chapterText = "Source: NCERT Class ${if (code.startsWith("le")) 12 else 11} textbook, Reprint 2026–27.\nOfficial source: https://ncert.nic.in/textbook/pdf/$code.pdf\n\n$extracted"
        )
        require(report.completedPasses == OfflineLearningEngine.REQUIRED_PASSES) {
            "Not all learning passes completed."
        }
        require(report.storedChunks > 0) { "No searchable text was indexed." }
        return report
    }

    fun importZip(
        context: Context,
        uri: Uri,
        coordinator: OfflineLearningCoordinator
    ): ImportReport {
        PDFBoxResourceLoader.init(context.applicationContext)
        var imported = 0
        var chunks = 0
        var cards = 0
        var skipped = 0
        var totalBytes = 0L
        val errors = mutableListOf<String>()

        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("The selected archive could not be opened.")

        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) {
                    zip.closeEntry()
                    continue
                }
                val fileName = entry.name.substringAfterLast('/').substringAfterLast('\\')
                val normalized = fileName.lowercase(Locale.ROOT).replace(" (1)", "")
                if (!normalized.endsWith(".pdf") ||
                    normalized in setOf("kebo1ps.pdf", "keph1ps.pdf", "keph2ps.pdf") ||
                    !normalized.startsWith("kebo") && !normalized.startsWith("keph")) {
                    skipped++
                    zip.closeEntry()
                    continue
                }

                try {
                    val bytes = ByteArrayOutputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var entryBytes = 0
                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            entryBytes += count
                            totalBytes += count
                            require(entryBytes <= MAX_ARCHIVE_ENTRY_BYTES) { "PDF is larger than the 30 MB import limit." }
                            require(totalBytes <= MAX_ARCHIVE_TOTAL_BYTES) { "Archive exceeds the 100 MB import limit." }
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    }
                    val baseName = normalized.removeSuffix(".pdf")
                    val chapter = chapterNames[baseName]
                        ?: throw IllegalArgumentException("Unrecognised NCERT chapter filename.")
                    val subject = if (baseName.startsWith("kebo")) "Biology" else "Physics"
                    val extracted = PDDocument.load(ByteArrayInputStream(bytes)).use { document ->
                        PDFTextStripper().getText(document).take(MAX_PDF_TEXT_CHARS)
                    }.trim()
                    require(extracted.length >= 100) { "No readable text was extracted from this PDF." }

                    val digest = MessageDigest.getInstance("SHA-256")
                        .digest(bytes).joinToString("") { "%02x".format(it) }
                    val report = coordinator.learnAndRemember(
                        sourceId = "user-ncert-$digest",
                        subject = subject,
                        classLevel = 11,
                        chapter = chapter,
                        chapterText = extracted
                    )
                    imported++
                    chunks += report.storedChunks
                    cards += report.generatedCards
                } catch (error: Exception) {
                    errors += "$fileName: ${error.message ?: "could not import"}"
                } finally {
                    zip.closeEntry()
                }
            }
        }
        return ImportReport(imported, chunks, cards, skipped, errors.take(12))
    }
}
