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
        assertEquals("Characters: 0", OfflineAssistant.handle("chars "))
    }

    @Test
    fun percentageCalculationWorksOffline() {
        assertEquals("Result: 36", OfflineAssistant.handle("percent 15 of 240"))
    }

    @Test
    fun supportedUnitConversionWorksOffline() {
        assertEquals("5 KM = 3.1069 MI", OfflineAssistant.handle("convert 5 km to miles"))
    }
}
