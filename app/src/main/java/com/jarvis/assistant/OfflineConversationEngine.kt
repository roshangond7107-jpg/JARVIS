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
            q in setOf("what are you doing", "whats up", "what is up", "lets talk", "talk to me", "im bored", "i am bored", "feeling bored", "tell me something interesting", "kya chal raha hai", "बात करो", "क्या चल रहा है", "मैं बोर हो रहा हूं", "मुझे बोरियत हो रही है") || q.startsWith("i am bored ") || q.startsWith("im bored ") ->
                reply("I’m here and ready to chat. We can talk about something random, explore an idea, or work through whatever is on your mind. What’s been going on?",
                    "मैं यहीं हूँ और बात करने के लिए तैयार हूँ। किसी random topic पर बात कर सकते हैं, कोई idea explore कर सकते हैं या जो मन में है उस पर बात कर सकते हैं। क्या चल रहा है?",
                    "Main yahin hoon, chat karte hain. Koi random topic, interesting idea ya jo tumhare mind mein chal raha hai—kuch bhi. Kya scene hai?")
            q in setOf("how was your day", "did you miss me", "are you having fun") ->
                reply("I don’t experience a day or feelings like a person, but I’m ready to pick up the conversation with you.",
                    "मेरा दिन या feelings इंसानों जैसी नहीं होतीं, लेकिन मैं बातचीत आगे बढ़ाने के लिए तैयार हूँ।",
                    "Mera day ya feelings human jaise nahi hote, but conversation continue karne ke liye ready hoon.")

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
            q in setOf("what is gravity", "define gravity", "gravity kya hai", "गुरुत्वाकर्षण क्या है", "गुरुत्व क्या है") ->
                reply("Gravity is the attractive interaction between objects with mass. Near Earth's surface it gives freely falling objects an acceleration of about 9.8 m/s², ignoring air resistance.",
                    "गुरुत्वाकर्षण द्रव्यमान वाली वस्तुओं के बीच आकर्षण है। पृथ्वी की सतह के पास मुक्त रूप से गिरती वस्तु का त्वरण, वायु प्रतिरोध न मानें तो, लगभग 9.8 m/s² होता है।",
                    "Gravity mass wali objects ke beech attraction hai. Earth surface ke paas free-fall acceleration approx 9.8 m/s² hota hai, air resistance ignore karke.")
            q in setOf("what is photosynthesis", "define photosynthesis", "photosynthesis kya hai", "प्रकाश संश्लेषण क्या है") ->
                reply("Photosynthesis is the process by which green plants, algae and some bacteria use light energy to convert carbon dioxide and water into energy-rich organic compounds; oxygen is released by oxygenic photosynthesis.",
                    "प्रकाश संश्लेषण वह प्रक्रिया है जिसमें हरे पौधे, शैवाल और कुछ बैक्टीरिया प्रकाश ऊर्जा की मदद से carbon dioxide और पानी से ऊर्जा-समृद्ध कार्बनिक पदार्थ बनाते हैं। Oxygenic photosynthesis में ऑक्सीजन निकलती है।",
                    "Photosynthesis mein green plants light energy use karke CO₂ aur water se energy-rich organic compounds banate hain; oxygenic process mein oxygen release hoti hai.")
            q in setOf("what is an atom", "define atom", "atom kya hai", "परमाणु क्या है") ->
                reply("An atom is the smallest unit of a chemical element that retains that element's chemical identity. It has a nucleus containing protons and usually neutrons, with electrons occupying surrounding orbitals.",
                    "परमाणु किसी रासायनिक तत्व की सबसे छोटी इकाई है जो उस तत्व की रासायनिक पहचान बनाए रखती है। इसके nucleus में protons और सामान्यतः neutrons होते हैं तथा electrons आसपास के orbitals में पाए जाते हैं।",
                    "Atom kisi element ki smallest unit hai jo uski chemical identity retain karti hai. Nucleus mein protons aur usually neutrons hote hain; electrons orbitals mein milte hain.")
            q in setOf("what is a cell", "define cell biology", "cell kya hai", "कोशिका क्या है") ->
                reply("A cell is the basic structural and functional unit of life. Some organisms consist of one cell, while plants and animals are multicellular.",
                    "कोशिका जीवन की मूल संरचनात्मक और क्रियात्मक इकाई है। कुछ जीव एक कोशिका के होते हैं, जबकि पौधे और जानवर बहुकोशिकीय होते हैं।",
                    "Cell life ki basic structural aur functional unit hai. Kuch organisms unicellular hote hain aur plants/animals multicellular.")
            q in setOf("what is dna", "define dna", "dna kya hai", "डीएनए क्या है") ->
                reply("DNA (deoxyribonucleic acid) is the hereditary material in cellular organisms. Its sequence stores biological information and helps guide development, function and inheritance.",
                    "DNA यानी deoxyribonucleic acid कोशिकीय जीवों का आनुवंशिक पदार्थ है। इसका sequence जैविक जानकारी रखता है और विकास, कार्य तथा वंशागति को निर्देशित करने में मदद करता है।",
                    "DNA hereditary material hai. Iska sequence biological information store karta hai aur development, function aur inheritance mein role play karta hai.")
            q in setOf("what is the solar system", "solar system kya hai", "सौर मंडल क्या है") ->
                reply("The Solar System consists of the Sun and the objects gravitationally bound to it, including eight planets, their moons, dwarf planets, asteroids and comets.",
                    "सौर मंडल में सूर्य और उससे गुरुत्वाकर्षण द्वारा बंधी वस्तुएँ शामिल हैं—आठ ग्रह, उनके चंद्रमा, बौने ग्रह, क्षुद्रग्रह और धूमकेतु।",
                    "Solar System mein Sun aur usse gravitationally bound objects hote hain—8 planets, moons, dwarf planets, asteroids aur comets.")
            q in setOf("what is the speed of light", "speed of light", "प्रकाश की गति कितनी है") ->
                reply("The speed of light in vacuum is exactly 299,792,458 metres per second (about 3.00 × 10⁸ m/s). Light travels more slowly through material media.",
                    "निर्वात में प्रकाश की गति ठीक 299,792,458 मीटर प्रति सेकंड (लगभग 3.00 × 10⁸ m/s) है। पदार्थों में प्रकाश की गति कम हो जाती है।",
                    "Vacuum mein light ki speed exactly 299,792,458 m/s hai (approx 3 × 10⁸ m/s); materials mein speed kam hoti hai.")
            q in setOf("what is water made of", "chemical formula of water", "water formula", "पानी का सूत्र क्या है") ->
                reply("A water molecule contains two hydrogen atoms covalently bonded to one oxygen atom. Its chemical formula is H₂O.",
                    "पानी के एक molecule में दो hydrogen atoms एक oxygen atom से covalent bond द्वारा जुड़े होते हैं। इसका रासायनिक सूत्र H₂O है।",
                    "Water molecule mein 2 hydrogen atoms aur 1 oxygen atom covalent bond se jude hote hain. Formula H₂O hai.")
            q in setOf("explain simply", "explain in simple words", "make it simple", "आसान भाषा में समझाओ", "सरल भाषा में समझाओ") ->
                reply("Sure. Tell me the topic or paste the passage, and I'll use the simplest explanation available from my offline knowledge.",
                    "ज़रूर। Topic बताइए या passage भेजिए; मैं उपलब्ध offline knowledge से आसान भाषा में समझाऊँगा।",
                    "Bilkul. Topic ya passage bhejo; main available offline knowledge se simple explain karunga.")
            q.startsWith("tell me about ") ->
                respond("what is " + q.removePrefix("tell me about ").trim(), languageMode, recentMessages)
            q.startsWith("explain ") ->
                respond("what is " + q.removePrefix("explain ").trim(), languageMode, recentMessages)
            else -> null
        }
    }

    /** Only clearly educational requests may search the imported study library. */
    fun isStudyRequest(input: String): Boolean {
        val q = normalize(input)
        if (q.isBlank()) return false

        // Strong domain markers are safe routing signals even when the user phrases
        // the request naturally (for example, "tell me about thermodynamics").
        val domainTerms = listOf(
            "neet", "ncert", "class 11", "class 12", "chapter", "thermodynamics",
            "kinetic theory", "oscillation", "physics", "chemistry", "biology",
            "botany", "zoology", "organic chemistry", "inorganic chemistry",
            "photosynthesis", "respiration", "cell", "dna", "rna", "atom", "molecule",
            "gravity", "kinematics", "motion", "force", "work energy", "electricity",
            "magnetism", "chemical bonding", "equilibrium", "periodic table",
            "mitochondria", "chloroplast", "enzyme", "hormone", "reproduction",
            "inheritance", "evolution", "human physiology", "plant physiology",
            "cell cycle", "cell division", "genetics", "biotechnology", "ecology",
            "biodiversity", "taxonomy", "morphology", "anatomy", "plant kingdom",
            "animal kingdom", "goc", "isomerism", "hydrocarbon", "electrochemistry",
            "thermodynamic", "waves", "optics", "semiconductor", "units and dimensions",
            "kinetic energy", "potential energy", "newton law", "periodic properties",
            "coordination compound", "aldehyde", "ketone", "amino acid", "protein",
            "mitosis", "meiosis", "photosynthetic", "श्वसन", "प्रकाश संश्लेषण",
            "कोशिका", "आनुवंशिकी", "वंशागति", "उत्क्रांति", "पारिस्थितिकी",
            "भौतिकी", "रसायन", "जीवविज्ञान", "अध्याय"
        )
        if (domainTerms.any(q::contains)) return true

        // These study artefacts are specific enough to indicate an academic task.
        // Generic verbs such as "explain", "solve", and "calculate" are deliberately
        // excluded: they also occur in ordinary conversation and everyday requests.
        val studyArtefacts = listOf(
            "formula", "equation", "numerical", "derive", "प्रश्न",
            "परिभाषा", "सूत्र", "हल करो"
        )
        return studyArtefacts.any(q::contains)
    }

    private fun normalize(value: String): String = value.lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s']"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun containsHindi(value: String): Boolean = value.any { it.code in 0x0900..0x097F }

    private fun isGreeting(value: String): Boolean = value in setOf(
        "hi", "hello", "hey", "hello jarvis", "hi jarvis", "hey jarvis",
        "नमस्ते", "नमस्कार", "हेलो", "हाय", "प्रणाम"
    )
}
