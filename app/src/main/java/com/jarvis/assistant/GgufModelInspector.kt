package com.jarvis.assistant

import java.io.File
import java.io.RandomAccessFile

/** Validates a local GGUF model container before JARVIS attempts native inference. */
data class GgufModelInspection(
    val file: File,
    val formatVersion: Long,
    val tensorCount: Long,
    val metadataEntryCount: Long,
    val sizeBytes: Long
) {
    val sizeMiB: Long get() = sizeBytes / (1024L * 1024L)
}

object GgufModelInspector {
    private const val MIN_HEADER_BYTES = 24L
    private const val MAX_SUPPORTED_VERSION = 3L

    /** Reads only the fixed header; it never loads multi-GB weights into RAM. */
    fun inspect(file: File): GgufModelInspection {
        require(file.exists() && file.isFile && file.canRead()) { "Choose a readable model file." }
        require(file.length() >= MIN_HEADER_BYTES) { "The model file is too small to contain a GGUF header." }
        RandomAccessFile(file, "r").use { input ->
            val magic = ByteArray(4)
            input.readFully(magic)
            require(magic.contentEquals(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte()))) {
                "This file is not a GGUF model (missing GGUF signature)."
            }
            val version = readUInt32LittleEndian(input)
            require(version in 2L..MAX_SUPPORTED_VERSION) { "GGUF version $version is unsupported by this validator." }
            val tensorCount = readUInt64LittleEndian(input)
            val metadataCount = readUInt64LittleEndian(input)
            require(tensorCount in 1L..10_000_000L) { "GGUF tensor count is invalid." }
            require(metadataCount in 1L..1_000_000L) { "GGUF metadata count is invalid." }
            return GgufModelInspection(file, version, tensorCount, metadataCount, file.length())
        }
    }

    /** Basic storage gate only; this is not a prediction of inference RAM needs. */
    fun hasStorageRoom(modelBytes: Long, availableBytes: Long, reserveBytes: Long = 256L * 1024L * 1024L): Boolean {
        if (modelBytes <= 0L || availableBytes < 0L || reserveBytes < 0L) return false
        return modelBytes <= availableBytes && availableBytes - modelBytes >= reserveBytes
    }

    private fun readUInt32LittleEndian(input: RandomAccessFile): Long {
        val b = ByteArray(4)
        input.readFully(b)
        return (b[0].toLong() and 0xff) or
            ((b[1].toLong() and 0xff) shl 8) or
            ((b[2].toLong() and 0xff) shl 16) or
            ((b[3].toLong() and 0xff) shl 24)
    }

    /** Rejects unsigned 64-bit values that cannot safely fit Kotlin's signed Long. */
    private fun readUInt64LittleEndian(input: RandomAccessFile): Long {
        val b = ByteArray(8)
        input.readFully(b)
        require((b[7].toInt() and 0x80) == 0) { "GGUF header value exceeds the supported signed 64-bit range." }
        var value = 0L
        for (i in 0..7) value = value or ((b[i].toLong() and 0xff) shl (i * 8))
        return value
    }
}
