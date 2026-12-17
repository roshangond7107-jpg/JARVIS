package com.jarvis.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TesseractRouterTest {
    @Test fun tesseractHasExactlyFiveNamedCores() {
        assertEquals(5, TesseractCore.STONE_COUNT)
        assertEquals(5, TesseractCore.cores.size)
        assertNotNull(TesseractCore.core("mind"))
        assertNotNull(TesseractCore.core("knowledge"))
        assertNotNull(TesseractCore.core("memory"))
        assertNotNull(TesseractCore.core("voice"))
        assertNotNull(TesseractCore.core("reality"))
    }

    @Test fun studyRequestsRouteToKnowledge() {
        assertEquals(TesseractRoute.STUDY, TesseractRouter.route("Teach me NCERT Biology"))
        assertEquals(TesseractRoute.STUDY, TesseractRouter.route("Make NEET revision notes"))
    }

    @Test fun recallRequestsRouteToMemory() {
        assertEquals(TesseractRoute.MEMORY, TesseractRouter.route("What did I say last time?"))
    }

    @Test fun voiceControlsRouteToVoice() {
        assertEquals(TesseractRoute.VOICE, TesseractRouter.route("Stop listening"))
    }

    @Test fun deviceAndResearchActionsRouteToReality() {
        assertEquals(TesseractRoute.TOOL, TesseractRouter.route("Search web for this"))
    }

    @Test fun generalQuestionsRouteToMindWithoutClaimingModelAvailability() {
        assertEquals(TesseractRoute.REASONING, TesseractRouter.route("Why does the sky look blue?"))
        assertTrue(TesseractCore.core("mind")!!.state == CoreState.IN_DEVELOPMENT)
    }

    @Test fun classifierExplainsRouteWithMatchedPhraseAndConfidence() {\n        val decision = TesseractRouter.classify("Please teach me NCERT Biology")\n        assertEquals(TesseractRoute.STUDY, decision.route)\n        assertEquals("ncert", decision.matchedPhrase)\n        assertTrue(decision.confidence > 0.5f)\n    }\n\n    @Test fun hindiAndHinglishRequestsRouteToStudy() {\n        assertEquals(TesseractRoute.STUDY, TesseractRouter.route("Biology padha do"))\n        assertEquals(TesseractRoute.STUDY, TesseractRouter.route("Ye concept samjha do"))\n    }\n\n    @Test fun explicitVoiceControlWinsOverStudyMention() {\n        assertEquals(TesseractRoute.VOICE, TesseractRouter.route("NCERT padhte waqt stop listening"))\n    }\n\n    @Test fun multiIntentCanActivateMoreThanOneCore() {\n        val routes = TesseractRouter.routes("Remember my NCERT Biology revision and read it aloud")\n        assertTrue(routes.contains(TesseractRoute.MEMORY))\n        assertTrue(routes.contains(TesseractRoute.STUDY))\n        assertTrue(routes.contains(TesseractRoute.VOICE))\n    }\n\n    @Test fun unmatchedMessageUsesMindOnly() {\n        assertEquals(listOf(TesseractRoute.REASONING), TesseractRouter.routes("Tell me a story"))\n    }\n\n    @Test fun blankPromptFallsBackToReasoningRoute() {
        assertEquals(TesseractRoute.REASONING, TesseractRouter.route("   "))
    }
}
