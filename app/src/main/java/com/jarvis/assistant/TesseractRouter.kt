package com.jarvis.assistant

/**
 * TESSERACT intent classification. It routes requests to existing app capabilities;
 * it does not generate answers or imply that an unfinished core is online.
 */
enum class TesseractRoute(val core: InfinityCore, val reason: String) {
    STUDY(InfinityCore.KNOWLEDGE, "Study or NCERT request"),
    MEMORY(InfinityCore.MEMORY, "Conversation recall or saved preference"),
    VOICE(InfinityCore.VOICE, "Speech or listening control"),
    TOOL(InfinityCore.REALITY, "Device action or external research"),
    REASONING(InfinityCore.MIND, "General explanation or open-ended reasoning")
}

data class TesseractRouteDecision(
    val route: TesseractRoute,
    val matchedPhrase: String?,
    /** Heuristic confidence, not a calibrated probability. */
    val confidence: Float,
    val normalizedInput: String
)

object TesseractRouter {
    private val studyTerms = listOf(
        "ncert", "neet", "biology", "physics", "chemistry", "chapter", "notes",
        "quiz", "revision", "explain this", "teach me", "study", "formula", "concept",
        "padhai", "padhao", "samjhao", "samjha do", "chapter padha", "revision kara",
        "biology padha", "physics padha", "chemistry padha", "neet ke"
    )
    private val memoryTerms = listOf(
        "remember", "memory", "last time", "previous chat", "chat history",
        "what did i say", "my preference", "continue our", "yaad rakho", "yaad hai",
        "pichli chat", "pichli baar", "maine kya kaha", "meri preference"
    )
    private val voiceTerms = listOf(
        "listen", "stop listening", "voice mode", "speak", "read aloud",
        "mute", "interrupt", "speech", "sunna band", "sun rahe ho",
        "bolkar batao", "awaaz", "voice chalu", "voice band"
    )
    private val toolTerms = listOf(
        "open app", "launch", "search web", "web search", "browser",
        "set alarm", "timer", "calculator", "device setting", "navigate",
        "app kholo", "browser kholo", "web par search", "alarm lagao",
        "timer lagao", "calculator kholo", "search karo online"
    )

    fun route(message: String): TesseractRoute = classify(message).route\n\n    fun routes(message: String): List<TesseractRoute> {\n        val text = normalize(message)\n        if (text.isEmpty()) return listOf(TesseractRoute.REASONING)\n        val found = listOf(\n            TesseractRoute.MEMORY to memoryTerms,\n            TesseractRoute.VOICE to voiceTerms,\n            TesseractRoute.TOOL to toolTerms,\n            TesseractRoute.STUDY to studyTerms\n        ).filter { (_, terms) -> terms.any { text.contains(normalize(it)) } }\n            .map { it.first }.distinct()\n        return found.ifEmpty { listOf(TesseractRoute.REASONING) }\n    }

    fun classify(message: String): TesseractRouteDecision {
        val text = normalize(message)
        if (text.isEmpty()) {
            return TesseractRouteDecision(TesseractRoute.REASONING, null, 0.0f, text)
        }
        // Explicit control/recall intents outrank generic study words in mixed prompts.
        val candidates = listOf(
            TesseractRoute.MEMORY to memoryTerms,
            TesseractRoute.VOICE to voiceTerms,
            TesseractRoute.TOOL to toolTerms,
            TesseractRoute.STUDY to studyTerms
        )
        for ((route, terms) in candidates) {
            val match = terms.firstOrNull { text.contains(normalize(it)) }
            if (match != null) {
                val confidence = when {
                    text == normalize(match) -> 0.96f
                    text.startsWith(normalize(match)) -> 0.90f
                    else -> 0.78f
                }
                return TesseractRouteDecision(route, match, confidence, text)
            }
        }
        return TesseractRouteDecision(TesseractRoute.REASONING, null, 0.55f, text)
    }

    private fun normalize(value: String): String =
        value.lowercase().trim().replace(Regex("\\s+"), " ")
}
