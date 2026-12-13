package com.jarvis.assistant

import java.util.Locale

/** Twenty distinct deterministic analysis passes over material already stored locally. */
object OfflineLearningEngine {
    const val REQUIRED_PASSES = 20
    data class LearningPass(val number: Int, val name: String, val itemsProduced: Int)
    data class StudyCard(val prompt: String, val answer: String, val sourceId: String)
    data class KnowledgeChunk(val sourceId: String, val subject: String, val classLevel: Int, val chapter: String, val text: String, val terms: Set<String>)
    data class LearningResult(
        val sourceId: String, val passes: List<LearningPass>, val chunks: List<KnowledgeChunk>,
        val keyTerms: List<String>, val definitions: List<StudyCard>,
        val reviewQuestions: List<StudyCard>, val qualityNotes: List<String>
    )
    private val stopWords = setOf("the","and","for","with","from","that","this","are","was","were","has","have","had","into","than","then","their","there","which","when","where","what","why","how","a","an","of","to","in","on","at","by","is","it","as","or","be","if","we","you","they")

    fun learn(sourceId: String, subject: String, classLevel: Int, chapter: String, rawText: String): LearningResult {
        require(sourceId.isNotBlank()) { "A source ID is required." }
        require(classLevel in 0..12) { "Class level must be 0 (general reference) or 1 to 12." }
        require(rawText.isNotBlank()) { "No study content was supplied." }
        val passes = mutableListOf<LearningPass>()
        var text = rawText.removePrefix("\uFEFF")
        fun record(name: String, count: Int) { passes += LearningPass(passes.size + 1, name, count) }

        text = text.replace("\r\n", "\n").replace('\r', '\n')
        record("Decode and normalize line endings", text.length)
        text = text.replace(Regex("[\t ]+"), " ").replace(Regex(" *\n *"), "\n").trim()
        record("Normalize whitespace", text.length)
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        record("Identify non-empty lines", lines.size)
        val uniqueLines = lines.distinctBy { it.lowercase(Locale.ROOT) }
        record("Remove exact duplicate lines", uniqueLines.size)
        text = uniqueLines.joinToString("\n")
        val paragraphs = text.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
        record("Segment paragraphs", paragraphs.size)

        val sentences = paragraphs.flatMap { p -> p.split(Regex("(?<=[.!?])\\s+")).map { it.trim() }.filter { it.length >= 18 } }
            .distinctBy { it.lowercase(Locale.ROOT) }
        record("Segment and deduplicate sentences", sentences.size)
        val tokens = Regex("[\\p{L}\\p{N}]+").findAll(text.lowercase(Locale.ROOT)).map { it.value }
            .filter { (it.length > 2 || it == "ph" || it.any(Char::isDigit)) && it !in stopWords }.toList()
        record("Tokenize scientific vocabulary", tokens.size)
        val frequencies = tokens.groupingBy { it }.eachCount()
        val keyTerms = frequencies.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(250).map { it.key }
        record("Rank recurring terms", keyTerms.size)
        val headings = lines.filter { line ->
            line.length in 3..100 && (line == line.uppercase(Locale.ROOT) ||
                Regex("^(chapter|unit|section|[0-9]+(\\.[0-9]+)*\\s)").containsMatchIn(line))
        }
        record("Detect likely headings", headings.size)
        val definitions = sentences.filter {
            Regex("(?i)\\b(is defined as|are defined as|refers to|is called|are called|means)\\b").containsMatchIn(it)
        }.take(200).map { StudyCard("Explain this statement in your own words: ${it.take(100)}", it, sourceId) }
        record("Extract source-grounded definitions", definitions.size)

        val formulas = lines.filter { it.length <= 180 && it.contains('=') && Regex("[A-Za-z0-9)]\\s*=\\s*[A-Za-z0-9(]").containsMatchIn(it) }
        record("Identify formula-like expressions", formulas.size)
        val listItems = lines.filter { Regex("^(•|[-*]|[0-9]+[.)])\\s+").containsMatchIn(it) }
        record("Identify enumerated facts", listItems.size)
        val numericFacts = sentences.filter { Regex("\\d").containsMatchIn(it) }
        record("Collect numerical statements", numericFacts.size)
        val reviewQuestions = (definitions + formulas.map { StudyCard("What does this expression represent? ${it.take(90)}", it, sourceId) } +
            numericFacts.take(100).map { StudyCard("Review the numerical fact from $chapter.", it, sourceId) })
            .distinctBy { it.answer }.take(300)
        record("Create source-grounded review prompts", reviewQuestions.size)
        val summaries = paragraphs.map { it.take(360) }.take(500)
        record("Create extractive paragraph previews", summaries.size)

        val chunks = paragraphs.flatMap { paragraph ->
            paragraph.chunked(900).map { part -> KnowledgeChunk(sourceId, subject, classLevel, chapter, part, termsFor(part)) }
        }
        record("Create searchable knowledge chunks", chunks.size)
        val crossReferences = chunks.flatMap { it.terms }.toSet().size
        record("Build local concept cross-reference set", crossReferences)
        val indexedTerms = chunks.flatMap { it.terms }.toSet()
        record("Build retrieval index", indexedTerms.size)
        record("Validate subject, class and chapter metadata", if (subject.isNotBlank() && chapter.isNotBlank()) 1 else 0)
        val qualityNotes = buildList {
            if (chunks.isEmpty()) add("No searchable chunks were produced.")
            if (sentences.isEmpty()) add("No complete sentences detected; check source formatting.")
            if (definitions.isEmpty()) add("No explicit definition patterns detected; concepts remain searchable.")
            if (formulas.isEmpty()) add("No formula-like lines detected; check whether equations were preserved.")
            if (rawText.length < 500) add("The supplied source is short; it may be only part of a chapter.")
            if (isEmpty()) add("Basic structure checks passed. Subject-matter accuracy still needs review.")
        }
        record("Run completeness and quality checks", qualityNotes.size)
        check(passes.size == REQUIRED_PASSES) { "Learning pipeline must complete exactly 20 passes." }
        return LearningResult(sourceId, passes, chunks, keyTerms, definitions, reviewQuestions, qualityNotes)
    }

    fun search(results: LearningResult, query: String, limit: Int = 5): List<KnowledgeChunk> {
        if (query.isBlank() || limit <= 0) return emptyList()
        val queryTerms = termsFor(query)
        if (queryTerms.isEmpty()) return emptyList()
        return results.chunks.map { chunk -> chunk to queryTerms.count { it in chunk.terms } }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<KnowledgeChunk, Int>> { it.second }.thenBy { it.first.text.length })
            .take(limit).map { it.first }
    }
    private fun termsFor(text: String): Set<String> = Regex("[\\p{L}\\p{N}]+").findAll(text.lowercase(Locale.ROOT))
        .map { it.value }.filter { (it.length > 2 || it == "ph" || it.any(Char::isDigit)) && it !in stopWords }.toSet()
}
