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
        ChapterAsset("neet_physics/waves.txt", "neet11-physics-waves-2026", "Physics", 11, "Waves"),
        ChapterAsset("neet_physics/thermodynamics_hinglish.txt", "neet11-physics-thermodynamics-hinglish-2026", "Physics", 11, "Thermodynamics (Hinglish)"),
        ChapterAsset("neet_physics/kinetic_theory_hinglish.txt", "neet11-physics-kinetic-theory-hinglish-2026", "Physics", 11, "Kinetic Theory (Hinglish)"),
        ChapterAsset("neet_physics/oscillations_hinglish.txt", "neet11-physics-oscillations-hinglish-2026", "Physics", 11, "Oscillations (Hinglish)"),
        ChapterAsset("neet_physics/waves_hinglish.txt", "neet11-physics-waves-hinglish-2026", "Physics", 11, "Waves (Hinglish)"),
        ChapterAsset("neet_physics/exercise_answer_checks.txt", "neet11-physics-answer-checks-2026", "Physics", 11, "Selected Exercise Answer Checks")
    )

    private val generalKnowledge = listOf(
        ChapterAsset("general_reference.txt", "general-reference-core-v1", "General Knowledge", 0, "General Reference")
    )

    fun seed(context: Context, coordinator: OfflineLearningCoordinator): List<OfflineLearningCoordinator.LearningReport> {
        val known = coordinator.learnedSourceIds().toSet()
        return (chapters + generalKnowledge).filterNot { it.sourceId in known }.map { chapter ->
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
