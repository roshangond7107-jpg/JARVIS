package com.jarvis.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineNeetKnowledgeBootstrapTest {
    @Test fun includesOnlyVerifiedUploadedPhysicsChapters() {
        assertEquals(4, OfflineNeetKnowledgeBootstrap.chapters.size)
        assertTrue(OfflineNeetKnowledgeBootstrap.chapters.all { it.subject == "Physics" && it.classLevel == 11 })
        assertEquals(
            setOf("Thermodynamics", "Kinetic Theory", "Oscillations", "Waves"),
            OfflineNeetKnowledgeBootstrap.chapters.map { it.chapter }.toSet()
        )
    }
}
