package com.jarvis.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceReplyPolicyTest {
    @Test
    fun automaticSpeechUsesOnlyTwoSentences() {
        assertEquals(
            "First sentence. Second sentence.",
            VoiceReplyPolicy.conciseForSpeech("First sentence. Second sentence. Third sentence.")
        )
    }

    @Test
    fun automaticSpeechCapsLongParagraphs() {
        val spoken = VoiceReplyPolicy.conciseForSpeech("A".repeat(400), maxChars = 80)
        assertEquals(81, spoken.length)
        assertEquals('…', spoken.last())
    }

    @Test
    fun unknownIntentRepliesStayShortAndMatchLanguage() {
        assertEquals("I didn't understand. Please rephrase.", VoiceReplyPolicy.notUnderstood("ENGLISH"))
        assertEquals("मैं समझ नहीं पाया। कृपया दोबारा कहें।", VoiceReplyPolicy.notUnderstood("HINDI"))
        assertEquals("Samajh nahi aaya. Ek baar phir bolo.", VoiceReplyPolicy.notUnderstood("HINGLISH"))
    }
}
