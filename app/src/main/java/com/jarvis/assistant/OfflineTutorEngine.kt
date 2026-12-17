package com.jarvis.assistant

import java.util.Locale

/**
 * Source-grounded offline tutor with query-intent formatting and relevance-ranked excerpts.
 * It can organize locally indexed text into a lesson, but does not fabricate missing facts.
 */
object OfflineTutorEngine {
    fun teach(query: String, hits: List<OfflineKnowledgeStore.StoredChunk>): String {
        if (hits.isEmpty()) return "I couldn't find a matching passage in my saved study library. Try a shorter concept name or check whether that chapter is stored offline."
        val selected = hits.take(5)
        val coreTerms = OfflineQueryIntelligence.terms(query).toSet()
        val sentences = selected.flatMap { chunk ->
            chunk.text.replace(Regex("\\s+"), " ")
                .split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.length in 30..420 }
                .map { sentence -> sentence to chunk }
        }.distinctBy { it.first.lowercase(Locale.ROOT) }
        val ranked = sentences.map { pair ->
            val terms = Regex("[\\p{L}\\p{N}]+").findAll(pair.first.lowercase(Locale.ROOT))
                .map { it.value }.toSet()
            val coreHits = coreTerms.count { it in terms }
            val aliasHits = OfflineQueryIntelligence.expand(coreTerms.toList()).count { it in terms } - coreHits
            val definitionBonus = if (Regex("(?i)\\b(is|are|means|defined as|refers to|consists of)\\b").containsMatchIn(pair.first)) 2 else 0
            pair to (coreHits * 5 + aliasHits + definitionBonus)
        }.sortedWith(compareByDescending<Pair<Pair<String, OfflineKnowledgeStore.StoredChunk>, Int>> { it.second }
            .thenBy { it.first.first.length })
            .map { it.first }.distinctBy { it.first.lowercase(Locale.ROOT) }.take(7)

        val q = query.lowercase(Locale.ROOT)
        val compareIntent = listOf("compare", "difference", "differentiate", "vs", "versus", "अंतर", "तुलना").any { q.contains(it) }
        val definitionIntent = listOf("define", "definition", "what is", "meaning", "kya hai", "क्या है").any { q.contains(it) }
        val revisionIntent = listOf("revise", "revision", "short notes", "quick notes", "exam", "neet", "important points", "याद").any { q.contains(it) }
        val processIntent = listOf("process", "steps", "mechanism", "how does", "कैसे होता").any { q.contains(it) }

        return buildString {
            appendLine("JARVIS OFFLINE PRO · SOURCE-BASED STUDY")
            appendLine("Topic: ${query.trim().take(120)}")
            appendLine()
            appendLine(when {
                compareIntent -> "KEY COMPARISON / DISTINCTIONS"
                definitionIntent -> "DEFINITION & CORE IDEA"
                processIntent -> "PROCESS / MECHANISM"
                revisionIntent -> "EXAM-FOCUSED REVISION"
                else -> "CORE CONCEPT"
            })
            appendLine(ranked.firstOrNull()?.first ?: selected.first().text.take(420).trim())
            appendLine()
            appendLine(if (processIntent) "STEPS / SUPPORTING DETAILS" else if (compareIntent) "POINTS THAT HELP DISTINGUISH THE CONCEPTS" else "EXPLAIN IT IN CONTEXT")
            val supporting = ranked.drop(1).take(5)
            if (supporting.isEmpty()) {
                selected.drop(1).forEachIndexed { index, chunk -> appendLine("${index + 1}. ${chunk.text.take(380).trim()}") }
            } else supporting.forEachIndexed { index, pair -> appendLine("${index + 1}. ${pair.first}") }
            appendLine()
            appendLine("ACTIVE RECALL")
            appendLine("• Close the answer and explain the core idea in your own words.")
            appendLine("• Name the key terms, relationship, or sequence you just studied.")
            appendLine("• For NEET, turn each key statement into a one-line question and test yourself.")
            appendLine()
            appendLine("CHECK YOUR UNDERSTANDING")
            appendLine("Without looking above: what is the central idea of ${query.trim().take(100)}?")
            appendLine()
            appendLine("LOCAL SOURCES")
            selected.map { if (it.classLevel == 0) "${it.subject} · ${it.chapter}" else "Class ${it.classLevel} ${it.subject} · ${it.chapter}" }
                .distinct().forEach { appendLine("• $it") }
            appendLine()
            append("This answer organizes stored passages only. It may omit context; verify important details against the original textbook.")
        }
    }
}
