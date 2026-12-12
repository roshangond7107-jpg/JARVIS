package com.jarvis.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineAssistantTest {
    @Test
    fun naturalLanguageCalculationWorksOffline() {
        assertEquals("Result: 50", OfflineAssistant.handle("calculate 450 divided by 9"))
        assertEquals("Result: 15", OfflineAssistant.handle("what is 12 plus 3"))
    }

    @Test
    fun characterCountDoesNotSubtractCommandPrefix() {
        assertEquals("Characters: 5", OfflineAssistant.handle("chars hello"))
    }

    @Test
    fun percentageCalculationWorksOffline() {
        assertEquals("Result: 36", OfflineAssistant.handle("percent 15 of 240"))
    }

    @Test
    fun averageRejectsInvalidTokensInsteadOfSilentlyIgnoringThem() {
        val result = OfflineAssistant.handle("average 10 nope 20") ?: ""
        org.junit.Assert.assertTrue(result.startsWith("Try: average"))
        assertEquals("Average: 15 (from 2 values)", OfflineAssistant.handle("average 10 20"))
    }

    @Test
    fun gcdAndLcmHandleZeroAndRejectLongMinimum() {
        assertEquals("GCD: 6", OfflineAssistant.handle("gcd -24 18"))
        assertEquals("LCM: 0", OfflineAssistant.handle("lcm 0 18"))
        val result = OfflineAssistant.handle("gcd -9223372036854775808 2") ?: ""
        org.junit.Assert.assertTrue(result.contains("supported signed 64-bit range"))
    }

    @Test
    fun simpleInterestRejectsOverflowingResults() {
        val result = OfflineAssistant.handle("simple interest 1e308 1e308 1e308")
        org.junit.Assert.assertNotNull(result)
        org.junit.Assert.assertTrue(result!!.contains("too large to calculate safely"))
    }

    @Test
    fun supportedUnitConversionWorksOffline() {
        assertEquals("5 KM = 3.1069 MI", OfflineAssistant.handle("convert 5 km to miles"))
    }
}
