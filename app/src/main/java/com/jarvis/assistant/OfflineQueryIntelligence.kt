package com.jarvis.assistant

import java.util.Locale

/**
 * Lightweight, fully offline query normalization and synonym expansion.
 * It improves retrieval only; it does not generate or fabricate textbook facts.
 */
internal object OfflineQueryIntelligence {
    private val stopWords = setOf(
        "what", "whats", "is", "are", "the", "a", "an", "of", "for", "in", "on",
        "explain", "define", "tell", "me", "about", "please", "how", "why", "does",
        "do", "can", "you", "and", "with", "from", "to", "ka", "ki", "ke", "kya",
        "hai", "hain", "batao", "samjhao", "samjha", "karo", "mein", "me", "par"
    )
    private val aliases = mapOf(
        "photosynthesis" to setOf("photosynthetic", "प्रकाश", "संश्लेषण"),
        "प्रकाश" to setOf("photosynthesis", "photosynthetic"),
        "संश्लेषण" to setOf("photosynthesis", "photosynthetic"),
        "respiration" to setOf("respiratory", "श्वसन"),
        "श्वसन" to setOf("respiration", "respiratory"),
        "cell" to setOf("cellular", "कोशिका"),
        "कोशिका" to setOf("cell", "cellular"),
        "mitosis" to setOf("mitotic", "समसूत्री"),
        "meiosis" to setOf("meiotic", "अर्धसूत्री"),
        "dna" to setOf("deoxyribonucleic", "genetic", "hereditary"),
        "rna" to setOf("ribonucleic"),
        "force" to setOf("न्यूटन", "newton", "motion"),
        "motion" to setOf("kinematics", "गति"),
        "गति" to setOf("motion", "kinematics"),
        "work" to setOf("energy", "कार्य"),
        "energy" to setOf("work", "ऊर्जा"),
        "ऊर्जा" to setOf("energy", "work"),
        "chemical" to setOf("chemistry", "रासायनिक"),
        "chemistry" to setOf("chemical", "रसायन"),
        "रसायन" to setOf("chemistry", "chemical"),
        "bond" to setOf("bonding", "chemical"),
        "bonding" to setOf("bond", "chemical"),
        "equilibrium" to setOf("balance", "साम्य"),
        "organic" to setOf("carbon", "कार्बनिक"),
        "carbon" to setOf("organic", "कार्बन"),
        "evolution" to setOf("natural", "selection", "विकास"),
        "genetics" to setOf("inheritance", "heredity", "वंशागति")
    )

    fun terms(query: String): List<String> =
        Regex("[\\p{L}\\p{N}]+").findAll(query.lowercase(Locale.ROOT))
            .map { it.value.trim() }
            .filter { it.length > 2 || it.any(Char::isDigit) || it in setOf("ph", "dna", "rna") }
            .filterNot { it in stopWords }
            .distinct()
            .take(24)
            .toList()

    /** Reuse the last study topic when the user asks a short follow-up, fully offline. */
    fun resolveFollowUp(query: String, previousQuestion: String?): String {
        val q = query.trim().lowercase(Locale.ROOT)
        val followUpPhrases = listOf(
            "explain more", "more detail", "in detail", "give example", "examples",
            "short notes", "make notes", "revise this", "repeat that", "simpler",
            "simplify", "in hindi", "hindi me", "hinglish", "why is that",
            "how so", "what about that", "और समझाओ", "उदाहरण", "हिंदी में",
            "फिर से", "सरल भाषा", "नोट्स", "और विस्तार"
        )
        val previous = previousQuestion?.trim()?.takeIf { it.length >= 4 } ?: return query
        val isFollowUp = followUpPhrases.any { q.contains(it) } ||
            q in setOf("explain it", "explain that", "more", "continue", "again", "example", "notes", "why", "how", "समझाओ", "और")
        if (!isFollowUp) return query
        return (previous.take(180) + " " + query.take(100)).trim()
    }

    fun expand(core: List<String>): List<String> {
        val all = linkedSetOf<String>()
        core.forEach { term ->
            all += term
            aliases[term]?.forEach { alias ->
                Regex("[\\p{L}\\p{N}]+").findAll(alias.lowercase(Locale.ROOT))
                    .map { it.value }.filter { it.length > 2 || it.any(Char::isDigit) }
                    .forEach { all += it }
            }
            // Conservative suffix variants help find NCERT word forms without stemming
            // arbitrary words or creating noisy partial matches.
            if (term.endsWith("ies") && term.length > 4) all += term.dropLast(3) + "y"
            if (term.endsWith("ing") && term.length > 5) all += term.dropLast(3)
            if (term.endsWith("s") && term.length > 4) all += term.dropLast(1)
        }
        return all.take(60).toList()
    }
}
