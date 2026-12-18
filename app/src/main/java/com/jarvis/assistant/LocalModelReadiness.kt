package com.jarvis.assistant

/** Conservative preflight guidance for local GGUF inference on Android. */
data class LocalModelReadiness(
    val modelBytes: Long,
    val deviceRamBytes: Long,
    val availableStorageBytes: Long,
    val estimatedWorkingRamBytes: Long,
    val storageReady: Boolean,
    val ramReady: Boolean,
    val recommendation: String
) {
    val readyForAttempt: Boolean get() = storageReady && ramReady
}

object LocalModelReadinessCheck {
    private const val MIN_STORAGE_RESERVE = 512L * 1024L * 1024L
    private const val FIXED_RUNTIME_RAM = 768L * 1024L * 1024L

    /**
     * Rough guard only: actual memory varies by architecture, quantization,
     * context length, KV cache and native backend. Never promise load success.
     */
    fun evaluate(modelBytes: Long, deviceRamBytes: Long, availableStorageBytes: Long): LocalModelReadiness {
        require(modelBytes > 0L) { "Model size must be positive." }
        require(deviceRamBytes > 0L) { "Device RAM must be positive." }
        require(availableStorageBytes >= 0L) { "Available storage cannot be negative." }

        val modelRam = modelBytes * 3L / 2L
        val workingRam = modelRam + FIXED_RUNTIME_RAM
        val usableRam = deviceRamBytes * 65L / 100L
        val storageReady = GgufModelInspector.hasStorageRoom(modelBytes, availableStorageBytes, MIN_STORAGE_RESERVE)
        val ramReady = workingRam <= usableRam
        val recommendation = when {
            readyForAttempt(storageReady, ramReady) -> "Preflight passed. Native load may still fail; start with a short context."
            !storageReady -> "Free device storage or choose a smaller quantized GGUF model."
            else -> "This model is likely too large for comfortable phone inference. Try a smaller 1B–3B quantized instruct model."
        }
        return LocalModelReadiness(modelBytes, deviceRamBytes, availableStorageBytes, workingRam, storageReady, ramReady, recommendation)
    }

    private fun readyForAttempt(storageReady: Boolean, ramReady: Boolean) = storageReady && ramReady
}
