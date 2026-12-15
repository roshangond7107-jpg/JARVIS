package com.jarvis.assistant

import java.util.Locale

/**
 * Deterministic, source-grounded offline tutor.
 * Organizes retrieved textbook passages into a short lesson without inventing facts.
 */
object OfflineTutorEngine {
    fun teach(query: String, hits: List<OfflineKnowledgeStore.StoredChunk>): String {
        if (hits.isEmpty()) return "I couldn't find a matching passage in my saved study library."
        val selected = hits.take(4)
        val sentences = selected.flatMap { chunk ->
            chunk.text.replace(Regex("\\s+"), " ")
                .split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.length in 35..360 }
                .map { sentence -> sentence to chunk }
        }.distinctBy { it.first.lowercase(Locale.ROOT) }
        val queryTerms = Regex("[\\p{L}\\p{N}]+").findAll(query.lowercase(Locale.ROOT))
            .map { it.value }.filter { it.length > 2 }.toSet()
        val ranked = sentences.map { pair ->
            val terms = Regex("[\\p{L}\\p{N}]+").findAll(pair.first.lowercase(Locale.ROOT))
                .map { it.value }.toSet()
            pair to queryTerms.count { it in terms }
        }.sortedWith(compareByDescending<Pair<Pair<String, OfflineKnowledgeStore.StoredChunk>, Int>> { it.second }
            .thenBy { it.first.first.length })
            .map { it.first }.distinctBy { it.first.lowercase(Locale.ROOT) }.take(6)
        return buildString {
            appendLine("JARVIS NCERT TUTOR")
            appendLine("Topic: \${query.trim().take(120)}")
            appendLine()
            appendLine("Let's learn from the saved textbook:")
            if (ranked.isEmpty()) {
                selected.forEachIndexed { index, chunk -> appendLine("\${index + 1}. \${chunk.text.take(360).trim()}") }
            } else {
                ranked.forEachIndexed { index, pair -> appendLine("\${index + 1}. \${pair.first}") }
            }
            appendLine()
            appendLine("Check your understanding:")
            appendLine("In your own words, what is the main idea of \${query.trim().take(100)}?")
            appendLine()
            appendLine("Sources:")
            selected.map { if (it.classLevel == 0) "\${it.subject} · \${it.chapter}" else "Class \${it.classLevel} \${it.subject} · \${it.chapter}" }
                .distinct().forEach { appendLine("• $it") }
            append("These are retrieved textbook passages organized as a lesson, not a claim of full AI model training.")
        }
    }
}
