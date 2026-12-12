package com.jarvis.assistant

import android.content.Context

/**
 * Seeds the on-device database from concise, source-derived study notes packaged with the app.
 * This is a one-time local import; it performs no network access.
 */
object OfflineNeetKnowledgeBootstrap {
    data class ChapterAsset(
        val assetName: String,
        val sourceId: String,
        val subject: String,
        val classLevel: Int,
        val chapter: String
    )

    val chapters = listOf(
        ChapterAsset("neet_physics/thermodynamics.txt", "neet11-physics-thermodynamics-2026", "Physics", 11, "Thermodynamics"),
        ChapterAsset("neet_physics/kinetic_theory.txt", "neet11-physics-kinetic-theory-2026", "Physics", 11, "Kinetic Theory"),
        ChapterAsset("neet_physics/oscillations.txt", "neet11-physics-oscillations-2026", "Physics", 11, "Oscillations"),
        ChapterAsset("neet_physics/waves.txt", "neet11-physics-waves-2026", "Physics", 11, "Waves")
    )

    fun seed(context: Context, coordinator: OfflineLearningCoordinator): List<OfflineLearningCoordinator.LearningReport> {
        val known = coordinator.learnedSourceIds().toSet()
        return chapters.filterNot { it.sourceId in known }.map { chapter ->
            val text = context.assets.open(chapter.assetName).bufferedReader(Charsets.UTF_8).use { it.readText() }
            coordinator.learnAndRemember(
                sourceId = chapter.sourceId,
                subject = chapter.subject,
                classLevel = chapter.classLevel,
                chapter = chapter.chapter,
                chapterText = text
            )
        }
    }
}
