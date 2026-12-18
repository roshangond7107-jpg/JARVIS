package com.jarvis.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModelReadinessTest {
    @Test fun smallModelCanPassConservativePreflight() {
        val result = LocalModelReadinessCheck.evaluate(
            modelBytes = 1_000_000_000L,
            deviceRamBytes = 8_000_000_000L,
            availableStorageBytes = 3_000_000_000L
        )
        assertTrue(result.storageReady)
        assertTrue(result.ramReady)
        assertTrue(result.readyForAttempt)
    }

    @Test fun largeModelOnLowRamFailsRamPreflight() {
        val result = LocalModelReadinessCheck.evaluate(
            modelBytes = 4_000_000_000L,
            deviceRamBytes = 4_000_000_000L,
            availableStorageBytes = 8_000_000_000L
        )
        assertTrue(result.storageReady)
        assertFalse(result.ramReady)
        assertFalse(result.readyForAttempt)
        assertTrue(result.recommendation.contains("smaller"))
    }

    @Test fun insufficientStorageIsReportedSeparately() {
        val result = LocalModelReadinessCheck.evaluate(
            modelBytes = 2_000_000_000L,
            deviceRamBytes = 12_000_000_000L,
            availableStorageBytes = 2_100_000_000L
        )
        assertFalse(result.storageReady)
        assertTrue(result.ramReady)
        assertFalse(result.readyForAttempt)
    }
}
