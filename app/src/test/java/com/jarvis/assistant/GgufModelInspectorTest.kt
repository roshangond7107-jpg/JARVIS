package com.jarvis.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class GgufModelInspectorTest {
    @Test fun inspectsHeaderWithoutReadingWholeModel() {
        val file = File.createTempFile("jarvis-model", ".gguf")
        try {
            file.writeBytes(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte()) +
                ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
                    .putInt(3).putLong(12).putLong(8).array())
            val result = GgufModelInspector.inspect(file)
            assertEquals(3L, result.formatVersion)
            assertEquals(12L, result.tensorCount)
            assertEquals(8L, result.metadataEntryCount)
            assertEquals(file.length(), result.sizeBytes)
        } finally { file.delete() }
    }

    @Test fun rejectsNonGgufFile() {
        val file = File.createTempFile("jarvis-model", ".bin")
        try {
            file.writeBytes(ByteArray(24))
            val error = runCatching { GgufModelInspector.inspect(file) }.exceptionOrNull()
            assertTrue(error?.message?.contains("not a GGUF") == true)
        } finally { file.delete() }
    }

    @Test fun storageCheckLeavesReserveAndRejectsInvalidSizes() {
        assertTrue(GgufModelInspector.hasStorageRoom(100, 400, 200))
        assertFalse(GgufModelInspector.hasStorageRoom(100, 250, 200))
        assertFalse(GgufModelInspector.hasStorageRoom(-1, 400, 200))
    }
}
