package com.jarvis.assistant

import android.content.Context

/**
 * Entry point for offline NEET knowledge ingestion and retrieval.
 * Call from a background executor for large chapters; no network APIs are used.
 */
class OfflineLearningCoordinator(context: Context) {
    private val store = OfflineKnowledgeStore(context.applicationContext)

    data class LearningReport(
        val sourceId: String,
        val completedPasses: Int,
        val storedChunks: Int,
        val generatedCards: Int,
        val qualityNotes: List<String>
    )

    fun learnAndRemember(
        sourceId: String,
        subject: String,
        classLevel: Int,
        chapter: String,
        chapterText: String
    ): LearningReport {
        val result = OfflineLearningEngine.learn(
            sourceId = sourceId,
            subject = subject,
            classLevel = classLevel,
            chapter = chapter,
            rawText = chapterText
        )
        store.save(result)
        return LearningReport(
            sourceId = result.sourceId,
            completedPasses = result.passes.size,
            storedChunks = result.chunks.size,
            generatedCards = (result.definitions + result.reviewQuestions).distinctBy { it.prompt + it.answer }.size,
            qualityNotes = result.qualityNotes
        )
    }

    fun search(query: String, limit: Int = 8): List<OfflineKnowledgeStore.StoredChunk> =
        store.search(query, limit)

    fun randomReviewCard(subjectQuery: String? = null): OfflineKnowledgeStore.StoredCard? =
        store.randomCard(subjectQuery)

    fun recordReview(card: OfflineKnowledgeStore.StoredCard, recalled: Boolean) =
        store.recordCardReview(card, recalled)

    fun learnedChapterCount(): Int = store.sourceCount()
    fun storedKnowledgeChunkCount(): Int = store.chunkCount()
    fun learnedSourceIds(): List<String> = store.learnedSources()
    fun removeChapter(sourceId: String) = store.deleteSource(sourceId)
    fun close() = store.close()
}
