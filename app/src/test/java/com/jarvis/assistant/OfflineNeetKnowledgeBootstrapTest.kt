package com.jarvis.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineNeetKnowledgeBootstrapTest {
    @Test fun includesVerifiedUploadedPhysicsChaptersAndBilingualCompanions() {
        assertEquals(9, OfflineNeetKnowledgeBootstrap.chapters.size)
        assertTrue(OfflineNeetKnowledgeBootstrap.chapters.all { it.subject == "Physics" && it.classLevel == 11 })
        assertEquals(
            setOf(
                "Thermodynamics", "Kinetic Theory", "Oscillations", "Waves",
                "Thermodynamics (Hinglish)", "Kinetic Theory (Hinglish)",
                "Oscillations (Hinglish)", "Waves (Hinglish)",
                "Selected Exercise Answer Checks"
            ),
            OfflineNeetKnowledgeBootstrap.chapters.map { it.chapter }.toSet()
        )
        assertTrue(OfflineNeetKnowledgeBootstrap.chapters.all { it.assetName.endsWith(".txt") })
    }
}
