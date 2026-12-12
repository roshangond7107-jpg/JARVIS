package com.jarvis.assistant

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.security.MessageDigest

/**
 * Imports a user-selected PDF entirely on-device.
 *
 * Call from a worker thread: PDF parsing and indexing are CPU/disk intensive.
 * Page-level source IDs make re-imports idempotent and keep page provenance
 * visible in search results. Scanned/image-only pages are flagged for OCR;
 * this importer never invents text for them.
 */
class OfflinePdfImporter(context: Context) {
    private val appContext = context.applicationContext

    data class ImportReport(
        val documentHash: String,
        val pageCount: Int,
        val indexedPages: Int,
        val emptyTextPages: List<Int>,
        val failedPages: List<Int>,
        val warnings: List<String>
    )

    fun import(
        uri: Uri,
        subject: String,
        classLevel: Int,
        chapter: String,
        displayName: String
    ): ImportReport {
        require(subject.isNotBlank()) { "Subject is required." }
        require(classLevel == 11 || classLevel == 12) { "Class level must be 11 or 12." }
        require(chapter.isNotBlank()) { "Chapter or unit is required." }

        PDFBoxResourceLoader.init(appContext)
        val tempFile = File.createTempFile("jarvis_neet_", ".pdf", appContext.cacheDir)
        val warnings = mutableListOf<String>()
        val emptyPages = mutableListOf<Int>()
        val failedPages = mutableListOf<Int>()
        var indexedPages = 0
        var pageCount = 0
        var hash = ""

        try {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Could not open the selected PDF.")
            input.use { source ->
                tempFile.outputStream().buffered().use { target ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= MAX_PDF_BYTES) { "PDF exceeds the 100 MB import limit." }
                        target.write(buffer, 0, read)
                    }
                }
            }
            require(tempFile.length() > 0L) { "The selected PDF is empty." }
            hash = sha256(tempFile)
            val coordinator = OfflineLearningCoordinator(appContext)
            try {
                PDDocument.load(tempFile).use { document ->
                    pageCount = document.numberOfPages
                    require(pageCount in 1..MAX_PAGES) { "PDF page count must be between 1 and $MAX_PAGES." }
                    val stripper = PDFTextStripper()
                    for (pageIndex in 0 until pageCount) {
                        val pageNumber = pageIndex + 1
                        try {
                            stripper.startPage = pageNumber
                            stripper.endPage = pageNumber
                            val pageText = stripper.getText(document).trim()
                            if (pageText.isBlank()) {
                                emptyPages += pageNumber
                                continue
                            }
                            val sourceId = "pdf:$hash:page:$pageNumber"
                            val pageChapter = "$chapter — page $pageNumber"
                            coordinator.learnAndRemember(
                                sourceId = sourceId,
                                subject = subject,
                                classLevel = classLevel,
                                chapter = pageChapter,
                                chapterText = pageText
                            )
                            indexedPages++
                        } catch (error: Exception) {
                            failedPages += pageNumber
                            warnings += "Page $pageNumber could not be indexed: ${error.message ?: "unknown error"}"
                        }
                    }
                }
            } finally {
                coordinator.close()
            }
        } finally {
            tempFile.delete()
        }

        if (emptyPages.isNotEmpty()) {
            warnings += "${emptyPages.size} page(s) contained no extractable text; scanned pages need a bundled offline OCR engine."
        }
        if (failedPages.isNotEmpty()) {
            warnings += "Import is partial. Re-importing the same PDF safely replaces already-indexed pages."
        }
        if (indexedPages == 0) {
            warnings += "No text pages were indexed. The document is not marked as learned."
        }
        if (displayName.isBlank()) warnings += "Original filename was not supplied; document hash is used for identity."

        return ImportReport(hash, pageCount, indexedPages, emptyPages, failedPages, warnings)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val MAX_PDF_BYTES = 100L * 1024L * 1024L
        const val MAX_PAGES = 1200
    }
}
