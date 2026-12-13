package com.jarvis.assistant

import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * A polished classic British assistant voice profile.
 * Uses voices already installed in Android; it does not download or clone a performer.
 */
object JarvisVoiceProfile {
    fun preferredLocale(languageMode: String, text: String, enabled: Boolean): Locale {
        val isHindi = languageMode == "HINDI" ||
            (languageMode == "HINGLISH" && text.any { it.code in 0x0900..0x097F }) ||
            (languageMode == "AUTO" && text.any { it.code in 0x0900..0x097F })
        return when {
            isHindi -> Locale.forLanguageTag("hi-IN")
            enabled -> Locale.UK
            languageMode == "ENGLISH" || languageMode == "HINGLISH" -> Locale.forLanguageTag("en-IN")
            else -> Locale.getDefault()
        }
    }

    fun configure(engine: TextToSpeech, locale: Locale, enabled: Boolean): Int {
        engine.setPitch(if (enabled && locale.language == "en") 0.92f else 1.0f)
        engine.setSpeechRate(if (enabled && locale.language == "en") 0.94f else 1.0f)
        if (enabled && locale.language == "en") {
            val installedBritishVoice = engine.voices
                ?.filter { it.locale.language == "en" && it.locale.country == "GB" }
                ?.sortedWith(compareByDescending<android.speech.tts.Voice> { !it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality })
                ?.firstOrNull()
            if (installedBritishVoice != null) {
                engine.voice = installedBritishVoice
                return TextToSpeech.LANG_AVAILABLE
            }
        }
        return engine.setLanguage(locale)
    }
}
