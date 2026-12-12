package com.jarvis.assistant

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Deterministic, privacy-first conversation skills.
 *
 * This is deliberately not presented as a generative language model: it handles common
 * conversational intents and simple context actions without network access or model files.
 * Unknown factual questions are left to the local knowledge retriever instead of guessed.
 */
object OfflineConversationEngine {
    fun respond(
        input: String,
        languageMode: String = "AUTO",
        recentMessages: List<ChatMessage> = emptyList()
    ): String? {
        val text = input.trim()
        if (text.isBlank()) return null
        val q = normalize(text)
        val hindi = languageMode.equals("HINDI", true) ||
            (languageMode.equals("AUTO", true) && containsHindi(text))
        val hinglish = languageMode.equals("HINGLISH", true)

        fun reply(en: String, hi: String, mix: String = hi): String =
            when {
                languageMode.equals("ENGLISH", true) -> en
                hinglish -> mix
                hindi -> hi
                else -> en
            }

        return when {
            isGreeting(q) -> reply(
                "Hello! I'm JARVIS. I'm ready. What would you like to work on?",
                "नमस्ते! मैं JARVIS हूँ। बताइए, आज किस काम में मदद करूँ?",
                "Hello! JARVIS ready hai. Batao, aaj kya karna hai?"
            )
            q in setOf("how are you", "how are you doing", "kaise ho", "kaisa hai", "कैसे हो", "कैसे हो जार्विस") ->
                reply("I'm running and ready to help. How are you doing?",
                    "मैं काम करने के लिए तैयार हूँ। आप कैसे हैं?",
                    "Main ready hoon! Tum kaise ho?")
            q in setOf("who are you", "what are you", "your name", "tum kaun ho", "तुम कौन हो", "आप कौन हैं") ->
                reply("I'm JARVIS, your on-device assistant. I can use offline tools, saved notes, and locally stored knowledge. I don't have a full generative model installed.",
                    "मैं JARVIS हूँ, आपका on-device assistant। मैं offline tools, saved notes और device में रखे knowledge का उपयोग कर सकता हूँ। मेरे अंदर अभी full generative AI model नहीं है।",
                    "Main JARVIS hoon — on-device assistant. Offline tools, notes aur saved knowledge use karta hoon; full generative model abhi installed nahi hai.")
            q in setOf("what can you do", "what can you do offline", "your features", "features", "help me", "मदद", "तुम क्या कर सकते हो") ->
                reply("Offline I can calculate, convert units, work with text and dates, roll dice, save quick notes, search imported study material, and hold basic conversations. I won't invent an answer when my stored knowledge doesn't cover it.",
                    "Offline मैं calculation, unit conversion, text/date tools, quick notes, imported study material की खोज और basic बातचीत कर सकता हूँ। जिस जानकारी का स्रोत मेरे पास नहीं होगा, उसे बनाकर नहीं बताऊँगा।",
                    "Offline main calculator, conversions, text/date tools, notes, imported study material search aur basic conversation kar sakta hoon. Unknown facts guess nahi karunga.")
            q in setOf("thank you", "thanks", "thankyou", "धन्यवाद", "शुक्रिया", "thanks jarvis", "thank you jarvis") ->
                reply("You're welcome. I'm here whenever you need help.",
                    "आपका स्वागत है। जब भी मदद चाहिए, बताइए।",
                    "You're welcome! Jab bhi help chahiye, bolo.")
            q in setOf("good morning", "good afternoon", "good evening", "good night", "शुभ प्रभात", "शुभ रात्रि") ->
                reply("Good day! What shall we focus on?",
                    "आपका दिन शुभ हो! आज किस पर ध्यान दें?",
                    "Good day! Aaj kis cheez par focus karein?")
            q in setOf("bye", "goodbye", "see you", "चलता हूं", "बाय", "फिर मिलेंगे") ->
                reply("Goodbye. Your saved notes and offline library will remain on this device.",
                    "अलविदा। आपके saved notes और offline library इसी device पर रहेंगे।",
                    "Bye! Tumhare saved notes aur offline library device par rahenge.")
            q in setOf("tell me a joke", "joke", "make me laugh", "एक जोक सुनाओ", "जोक सुनाओ") ->
                reply("Why did the computer go to the doctor? It had a virus.",
                    "कंप्यूटर डॉक्टर के पास क्यों गया? उसे वायरस हो गया था!",
                    "Computer doctor ke paas kyun gaya? Usko virus ho gaya tha!")
            q in setOf("motivate me", "motivation", "i need motivation", "मुझे मोटिवेट करो", "हौसला बढ़ाओ") ->
                reply("Make the next step small enough to start now. Consistency grows from completed steps, not perfect plans.",
                    "अगला कदम इतना छोटा रखिए कि अभी शुरू कर सकें। लगातार छोटे कदम पूरे करने से ही प्रगति बनती है।",
                    "Next step itna small rakho ki abhi start ho sake. Progress perfect plans se nahi, completed steps se banti hai.")
            q in setOf("what time is it", "time now", "समय क्या हुआ है", "टाइम बताओ") ->
                "Local time: " + LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH))
            q in setOf("what is today's date", "today date", "date today", "आज की तारीख", "आज कौन सी तारीख है") ->
                "Today: " + LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM uuuu", Locale.ENGLISH))
            q in setOf("repeat that", "repeat", "say that again", "last answer", "पिछला जवाब दोहराओ", "फिर से बोलो") -> {
                val previous = recentMessages.lastOrNull { !it.fromUser && it.text.isNotBlank() }?.text
                previous?.let { "Previous answer:\n$it" }
                    ?: reply("There isn't an earlier answer in this conversation yet.",
                        "इस बातचीत में अभी इससे पहले कोई जवाब नहीं है।")
            }
            q in setOf("what did i ask", "what was my last question", "mera last question kya tha", "मैंने क्या पूछा था") -> {
                val previous = recentMessages.lastOrNull { it.fromUser && it.text.isNotBlank() }?.text
                previous?.let { "Your previous message was: $it" }
                    ?: reply("You haven't asked a question in this conversation yet.",
                        "इस बातचीत में आपने अभी कोई सवाल नहीं पूछा है।")
            }
            q in setOf("are you offline", "can you work offline", "do you need internet", "क्या तुम ऑफलाइन काम करते हो") ->
                reply("My built-in tools and saved knowledge work offline. Live web search and any configured remote AI service need internet. Speech recognition availability depends on the Android speech provider.",
                    "मेरे built-in tools और saved knowledge offline चलते हैं। Live web search और remote AI service के लिए internet चाहिए। Voice recognition Android speech provider पर निर्भर करता है।",
                    "Mere built-in tools aur saved knowledge offline chalte hain. Live web search/remote AI ko internet chahiye; speech recognition Android provider par depend karta hai.")
            q in setOf("what is ai", "define artificial intelligence", "artificial intelligence kya hai", "एआई क्या है", "कृत्रिम बुद्धिमत्ता क्या है") ->
                reply("Artificial intelligence (AI) is a field of computing that builds systems able to perform tasks such as pattern recognition, prediction, language processing, and decision support.",
                    "Artificial Intelligence यानी AI कंप्यूटर विज्ञान का क्षेत्र है, जिसमें ऐसे systems बनाए जाते हैं जो pattern पहचानने, अनुमान लगाने, भाषा समझने और निर्णय में सहायता जैसे काम कर सकें।",
                    "AI computer science ka field hai jisme systems pattern recognition, prediction, language processing aur decision support jaise tasks karte hain.")
            q in setOf("what is the internet", "define internet", "internet kya hai", "इंटरनेट क्या है") ->
                reply("The internet is a worldwide network of connected computer networks that exchange information using shared communication protocols.",
                    "Internet आपस में जुड़े computer networks का वैश्विक जाल है, जिसके ज़रिए devices तय communication protocols से जानकारी साझा करते हैं।",
                    "Internet connected computer networks ka global network hai, jahan devices protocols ke through information share karte hain.")
            q in setOf("what is memory", "do you remember me", "do you have memory", "क्या तुम्हें याद रहता है") ->
                reply("I can use the conversation history and notes saved by this app on this device. That is stored information, not human-like memory or learning.",
                    "मैं इस app में device पर saved conversation history और notes इस्तेमाल कर सकता हूँ। यह stored information है, इंसानों जैसी याददाश्त या अपने-आप सीखना नहीं।",
                    "Main app ke saved conversation history aur notes use kar sakta hoon. Ye stored data hai, human-like memory ya self-learning nahi.")
            q in setOf("explain simply", "explain in simple words", "make it simple", "आसान भाषा में समझाओ", "सरल भाषा में समझाओ") ->
                reply("Sure. Tell me the topic or paste the passage, and I'll use the simplest explanation available from my offline knowledge.",
                    "ज़रूर। Topic बताइए या passage भेजिए; मैं उपलब्ध offline knowledge से आसान भाषा में समझाऊँगा।",
                    "Bilkul. Topic ya passage bhejo; main available offline knowledge se simple explain karunga.")
            else -> null
        }
    }

    private fun normalize(value: String): String = value.lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}\\s']"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun containsHindi(value: String): Boolean = value.any { it in '\\u0900'..'\\u097F' }

    private fun isGreeting(value: String): Boolean = value in setOf(
        "hi", "hello", "hey", "hello jarvis", "hi jarvis", "hey jarvis",
        "नमस्ते", "नमस्कार", "हेलो", "हाय", "प्रणाम"
    )
}
