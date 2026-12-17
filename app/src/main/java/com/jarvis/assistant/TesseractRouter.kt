package com.jarvis.assistant

/**
 * Lightweight intent routing for TESSERACT's five capability domains.
 * This is a handoff hint for existing features, not an AI model or a response generator.
 */
enum class TesseractRoute(val core: InfinityCore, val reason: String) {
    STUDY(InfinityCore.KNOWLEDGE, "Study or NCERT request"),
    MEMORY(InfinityCore.MEMORY, "Conversation recall or saved preference"),
    VOICE(InfinityCore.VOICE, "Speech or listening control"),
    TOOL(InfinityCore.REALITY, "Device action or external research"),
    REASONING(InfinityCore.MIND, "General explanation or open-ended reasoning")
}

object TesseractRouter {
    private val studyTerms = listOf(
        "ncert", "neet", "biology", "physics", "chemistry", "chapter", "notes",
        "quiz", "revision", "explain this", "teach me", "study", "formula", "concept"
    )
    private val memoryTerms = listOf(
        "remember", "memory", "last time", "previous chat", "chat history",
        "what did i say", "my preference", "continue our"
    )
    private val voiceTerms = listOf(
        "listen", "stop listening", "voice mode", "speak", "read aloud",
        "mute", "interrupt", "speech"
    )
    private val toolTerms = listOf(
        "open app", "launch", "search web", "web search", "browser",
        "set alarm", "timer", "calculator", "device setting", "navigate"
    )

    fun route(message: String): TesseractRoute {
        val text = message.trim().lowercase()
        if (text.isEmpty()) return TesseractRoute.REASONING
        return when {
            memoryTerms.any { text.contains(it) } -> TesseractRoute.MEMORY
            voiceTerms.any { text.contains(it) } -> TesseractRoute.VOICE
            toolTerms.any { text.contains(it) } -> TesseractRoute.TOOL
            studyTerms.any { text.contains(it) } -> TesseractRoute.STUDY
            else -> TesseractRoute.REASONING
        }
    }
}
