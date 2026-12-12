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
    fun leavesUnknownQuestionsForKnowledgeSearch() {
        assertNull(OfflineConversationEngine.respond("Who won a specific local event yesterday?"))
    }
}
