package com.jarvis.assistant

/**
 * TESSERACT is JARVIS's five-core capability map.
 * The stones are functional domains, not claims of magically trained intelligence.
 * Runtime availability is reported honestly so UI can distinguish live features
 * from capabilities still being developed.
 */
enum class InfinityCore(
    val title: String,
    val glyph: String,
    val purpose: String,
    val currentCapability: String,
    val state: CoreState
) {
    MIND(
        "MIND", "✦", "Reasoning and language generation",
        "Offline rules/tutor now; native GGUF language-model runtime is being built.",
        CoreState.IN_DEVELOPMENT
    ),
    KNOWLEDGE(
        "KNOWLEDGE", "◇", "NCERT and searchable local learning material",
        "Local indexed knowledge, NCERT sync/import, and study tutor are available; coverage depends on downloaded/indexed content.",
        CoreState.ACTIVE
    ),
    MEMORY(
        "MEMORY", "◉", "Conversation continuity and saved preferences",
        "Local conversation history and saved-memory context are available.",
        CoreState.ACTIVE
    ),
    VOICE(
        "VOICE", "≈", "Speech input, spoken replies, and voice-session control",
        "Android speech recognition and TTS / background voice features are integrated; device permissions and services apply.",
        CoreState.ACTIVE
    ),
    REALITY(
        "REALITY", "⌁", "Device tools, research, and controlled actions",
        "App tools and optional web research exist; actions remain explicit and permission-bound.",
        CoreState.ACTIVE
    )
}

enum class CoreState { ACTIVE, IN_DEVELOPMENT, OFFLINE, UNAVAILABLE }

object TesseractCore {
    const val NAME = "TESSERACT"
    const val STONE_COUNT = 5

    val cores: List<InfinityCore> = InfinityCore.entries

    fun statusSummary(): String =
        "${cores.count { it.state == CoreState.ACTIVE }} ACTIVE · " +
            "${cores.count { it.state == CoreState.IN_DEVELOPMENT }} IN DEVELOPMENT · " +
            "${cores.size} TOTAL CORES"

    fun core(name: String): InfinityCore? =
        cores.firstOrNull { it.name.equals(name, ignoreCase = true) || it.title.equals(name, ignoreCase = true) }
}
