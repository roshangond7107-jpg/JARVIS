package com.jarvis.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineConversationEngineTest {
    @Test
    fun handlesCommonGreetingsAndIdentityOffline() {
        assertTrue(OfflineConversationEngine.respond("hello")!!.contains("Hello"))
        assertTrue(OfflineConversationEngine.respond("who are you")!!.contains("JARVIS"))
    }

    @Test
    fun supportsHindiAndHinglishReplies() {
        assertTrue(OfflineConversationEngine.respond("hello", "HINDI")!!.contains("नमस्ते"))
        assertTrue(OfflineConversationEngine.respond("hello", "HINGLISH")!!.contains("JARVIS ready hai"))
    }

    @Test
    fun providesTransparentOfflineCapabilityExplanation() {
        val answer = OfflineConversationEngine.respond("can you work offline")!!
        assertTrue(answer.contains("offline", ignoreCase = true))
        assertTrue(answer.contains("internet", ignoreCase = true))
    }

    @Test
    fun canRepeatPreviousAssistantAnswer() {
        val history = listOf(
            ChatMessage(true, "hello"),
            ChatMessage(false, "Welcome back.")
        )
        assertEquals("Previous answer:\nWelcome back.",
            OfflineConversationEngine.respond("repeat that", recentMessages = history))
    }

    @Test
    fun canRecallPreviousUserMessageWithoutGuessing() {
        val history = listOf(ChatMessage(true, "Explain gravity"))
        assertEquals("Your previous message was: Explain gravity",
            OfflineConversationEngine.respond("what did I ask", recentMessages = history))
    }

    @Test
    fun studyLibraryRequiresAnExplicitLearningIntent() {
        assertTrue(OfflineConversationEngine.isStudyRequest("Explain Class 11 thermodynamics"))
        assertTrue(OfflineConversationEngine.isStudyRequest("NEET biology cell chapter"))
        assertTrue(OfflineConversationEngine.isStudyRequest("इस formula को समझाओ"))
        assertEquals(false, OfflineConversationEngine.isStudyRequest("I am bored, talk to me"))
        assertEquals(false, OfflineConversationEngine.isStudyRequest("What are you doing today?"))
        assertEquals(false, OfflineConversationEngine.isStudyRequest("Explain why my phone battery drains quickly"))
        assertEquals(false, OfflineConversationEngine.isStudyRequest("Calculate my monthly expenses"))
        assertEquals(false, OfflineConversationEngine.isStudyRequest("Wave goodbye to everyone"))
        assertTrue(OfflineConversationEngine.isStudyRequest("Explain the first law of thermodynamics"))
        assertTrue(OfflineConversationEngine.isStudyRequest("Calculate this physics numerical"))
    }
    @Test
    fun respondsToCasualSmallTalkWithoutStudyRouting() {
        assertTrue(OfflineConversationEngine.respond("I am bored, talk to me")!!.contains("ready to chat"))
        assertTrue(OfflineConversationEngine.respond("क्या चल रहा है", "HINDI")!!.contains("बात करने के लिए तैयार"))
    }
    @Test
    fun understandsNaturalPhrasingForKnownOfflineTopics() {
        assertTrue(OfflineConversationEngine.respond("tell me about photosynthesis")!!.contains("Photosynthesis"))
        assertTrue(OfflineConversationEngine.respond("explain gravity")!!.contains("Gravity"))
        assertNull(OfflineConversationEngine.respond("explain why my phone battery drains"))
    }

    @Test
    fun leavesUnknownQuestionsForKnowledgeSearch() {
        assertNull(OfflineConversationEngine.respond("Who won a specific local event yesterday?"))
    }
}
