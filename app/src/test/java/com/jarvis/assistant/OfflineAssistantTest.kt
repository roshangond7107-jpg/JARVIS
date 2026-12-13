package com.jarvis.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineAssistantTest {
    @Test
    fun naturalLanguageCalculationWorksOffline() {
        assertEquals("Result: 50", OfflineAssistant.handle("calculate 450 divided by 9"))
        assertEquals("Result: 15", OfflineAssistant.handle("what is 12 plus 3"))
        assertEquals(null, OfflineAssistant.handle("what is photosynthesis"))
        assertEquals(null, OfflineAssistant.handle("what is your plan for today"))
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
    fun compoundInterestAndPercentageChangeWorkOffline() {
        assertEquals("Compound interest: 102.5 | Total amount: 1,102.5", OfflineAssistant.handle("compound interest 1000 5 2"))
        assertEquals("Percentage change: 25% increase", OfflineAssistant.handle("change percent 80 100"))
        assertEquals("Percentage change: 25% decrease", OfflineAssistant.handle("change percent 100 75"))
        val invalid = OfflineAssistant.handle("change percent 0 100") ?: ""
        org.junit.Assert.assertTrue(invalid.startsWith("Try: change percent"))
        org.junit.Assert.assertTrue((OfflineAssistant.handle("compound interest 1000 nope 2") ?: "").startsWith("Try: compound interest"))
        org.junit.Assert.assertTrue((OfflineAssistant.handle("change percent 80 nope") ?: "").startsWith("Try: change percent"))
        org.junit.Assert.assertTrue((OfflineAssistant.handle("simple interest 1000 nope 2") ?: "").startsWith("Try: simple interest"))
    }

    @Test
    fun v050AddsExpandedNumberCommands() {
        assertEquals("Result: 144", OfflineAssistant.handle("square 12"))
        assertEquals("Result: 125", OfflineAssistant.handle("cube 5"))
        assertEquals("Square root: 9", OfflineAssistant.handle("sqrt 81"))
        assertEquals("Square root: 9", OfflineAssistant.handle("square root 81"))
        assertEquals("Result: 1,024", OfflineAssistant.handle("power 2 10"))
        assertEquals("Absolute value: 25", OfflineAssistant.handle("absolute -25"))
        assertEquals("Reciprocal: 0.25", OfflineAssistant.handle("reciprocal 4"))
        assertEquals("17 is odd.", OfflineAssistant.handle("even or odd 17"))
        assertEquals("Factors of 12: 1, 2, 3, 4, 6, 12", OfflineAssistant.handle("factors 12"))
        assertEquals((1..10).joinToString("\n") { "12 × $it = ${12 * it}" }, OfflineAssistant.handle("table 12"))
        assertEquals((1..10).joinToString("\n") { "12 × $it = ${12 * it}" }, OfflineAssistant.handle("multiplication table 12"))
    }

    @Test
    fun newNumberCommandsRejectInvalidAndUnsafeInputs() {
        assertTrue((OfflineAssistant.handle("sqrt -1") ?: "").contains("non-negative"))
        assertTrue((OfflineAssistant.handle("reciprocal 0") ?: "").contains("non-zero"))
        assertTrue((OfflineAssistant.handle("factors 0") ?: "").startsWith("Enter a positive"))
        assertTrue((OfflineAssistant.handle("power 2 nope") ?: "").startsWith("Try: power"))
        assertTrue((OfflineAssistant.handle("power 2 nope 10") ?: "").startsWith("Try: power"))
        assertTrue((OfflineAssistant.handle("random 1 nope") ?: "").startsWith("Try: random"))
        assertTrue((OfflineAssistant.handle("square 1e308") ?: "").contains("too large"))
    }

    @Test
    fun supportedUnitConversionWorksOffline() {
        assertEquals("5 KM = 3.1069 MI", OfflineAssistant.handle("convert 5 km to miles"))
        assertEquals("250 CM = 2.5 M", OfflineAssistant.handle("convert 250 cm to m"))
        assertEquals("750 ML = 0.75 L", OfflineAssistant.handle("convert 750 ml to liters"))
        assertEquals("2 H = 120 MIN", OfflineAssistant.handle("convert 2 hours to minutes"))
        assertEquals("20 C = 68 F", OfflineAssistant.handle("convert 20 c to f"))
        assertEquals("1,000 G = 1 KG", OfflineAssistant.handle("convert 1000 g to kg"))
    }
}
