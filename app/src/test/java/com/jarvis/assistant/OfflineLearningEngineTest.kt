package com.jarvis.assistant

import org.junit.Assert.*
import org.junit.Test

class OfflineLearningEngineTest {
    private val sample = """
        PHOTOSYNTHESIS

        Photosynthesis is defined as the process by which green plants prepare food.
        Chlorophyll absorbs light energy during photosynthesis.
        The pH of the solution affects enzyme activity.
        The rate of photosynthesis depends on light intensity and carbon dioxide concentration.
        6CO2 + 6H2O = C6H12O6 + 6O2
    """.trimIndent()

    @Test fun completesTwentyDistinctAnalysisPassesOffline() {
        val result = OfflineLearningEngine.learn("bio11-ch1", "Biology", 11, "Photosynthesis", sample)
        assertEquals(20, result.passes.size)
        assertEquals((1..20).toList(), result.passes.map { it.number })
        assertEquals(20, result.passes.map { it.name }.distinct().size)
        assertTrue(result.chunks.isNotEmpty())
        assertTrue(result.keyTerms.isNotEmpty())
    }
    @Test fun searchFindsRelevantChapterContent() {
        val result = OfflineLearningEngine.learn("bio11-ch1", "Biology", 11, "Photosynthesis", sample)
        assertTrue(OfflineLearningEngine.search(result, "chlorophyll absorbs light", 3).first().text.contains("Chlorophyll"))
    }
    @Test fun searchFindsShortScientificTermsLikePh() {
        val result = OfflineLearningEngine.learn("bio11-ch1", "Biology", 11, "Photosynthesis", sample)
        assertTrue(OfflineLearningEngine.search(result, "pH", 3).any { it.text.contains("pH") })
    }
    @Test fun generatedCardsStayGroundedInSourceText() {
        val result = OfflineLearningEngine.learn("bio11-ch1", "Biology", 11, "Photosynthesis", sample)
        assertTrue(result.definitions.any { it.answer.contains("Photosynthesis is defined as") })
        assertTrue(result.reviewQuestions.any { it.answer.contains("6CO2") })
    }
    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyMaterial() {
        OfflineLearningEngine.learn("empty", "Biology", 11, "Empty", " ")
    }
}
