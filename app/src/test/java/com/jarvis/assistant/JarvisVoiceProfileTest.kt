package com.jarvis.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class JarvisVoiceProfileTest {
    @Test fun classicProfileUsesBritishEnglishForEnglishSpeech() {
        assertEquals("en-GB", JarvisVoiceProfile.preferredLocale("ENGLISH", "Hello there.", true).toLanguageTag())
    }

    @Test fun classicProfilePreservesHindiSpeech() {
        assertEquals("hi-IN", JarvisVoiceProfile.preferredLocale("HINGLISH", "नमस्ते", true).toLanguageTag())
    }

    @Test fun disabledProfileKeepsIndianEnglishMode() {
        assertEquals("en-IN", JarvisVoiceProfile.preferredLocale("ENGLISH", "Hello.", false).toLanguageTag())
    }
}
