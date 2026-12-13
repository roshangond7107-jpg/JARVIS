package com.jarvis.assistant

/** Keeps automatic voice replies conversational while leaving the full answer in chat. */
object VoiceReplyPolicy {
    fun conciseForSpeech(text: String, maxChars: Int = 260, maxSentences: Int = 2): String {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return clean
        val safeLimit = maxChars.coerceAtLeast(24)
        val safeSentences = maxSentences.coerceAtLeast(1)
        val selected = clean.split(Regex("(?<=[.!?।])\\s+"))
            .filter { it.isNotBlank() }
            .take(safeSentences)
            .joinToString(" ")
        if (selected.length <= safeLimit) return selected
        val fragment = selected.take(safeLimit).trimEnd()
        val boundary = fragment.lastIndexOf(' ')
        return (if (boundary >= safeLimit / 2) fragment.substring(0, boundary) else fragment).trimEnd() + "…"
    }

    fun notUnderstood(languageMode: String): String = when (languageMode.uppercase()) {
        "HINDI" -> "मैं समझ नहीं पाया। कृपया दोबारा कहें।"
        "HINGLISH" -> "Samajh nahi aaya. Ek baar phir bolo."
        else -> "I didn't understand. Please rephrase."
    }
}
