package com.suna.player

import com.suna.player.data.DocumentBuffer
import com.suna.player.data.readDocumentText
import java.io.ByteArrayInputStream
import java.nio.charset.CharacterCodingException
import org.junit.Assert.*
import org.junit.Test

class DocumentBufferTest {
    @Test fun byteLimitIncludesTheBomAndHandlesMultibyteTextAcrossReads() {
        val text = "x".repeat(8188) + "सुन"
        val bytes = ("\uFEFF" + text).encodeToByteArray()
        assertEquals(text, bytes.inputStream().readDocumentText(bytes.size, strict = true))
        assertThrows(IllegalArgumentException::class.java) {
            bytes.inputStream().readDocumentText(bytes.size - 1, strict = true)
        }
    }

    @Test fun aDamagedBackupCannotSilentlyChangeNamesAndLyrics() {
        val incomplete = byteArrayOf(0x61, 0xC3.toByte())
        assertThrows(CharacterCodingException::class.java) {
            incomplete.inputStream().readDocumentText(2, strict = true)
        }
        assertEquals("a\uFFFD", incomplete.inputStream().readDocumentText(2))
    }

    @Test fun bothWaysOfWritingRejectOverflowBeforeChangingTheDocument() {
        val document = DocumentBuffer(3)
        document.write('a'.code)
        document.write("zbc".encodeToByteArray(), 1, 2)
        assertThrows(IllegalArgumentException::class.java) { document.write(0) }
        assertThrows(IllegalArgumentException::class.java) { document.write(byteArrayOf(1, 2)) }
        assertEquals("abc", document.text(strict = true))
    }

    @Test fun aNonProgressingDocumentProviderIsRejected() {
        val broken = object : ByteArrayInputStream(byteArrayOf(1)) {
            override fun read(b: ByteArray, off: Int, len: Int): Int = 0
        }
        assertThrows(IllegalStateException::class.java) { broken.readDocumentText(10) }
    }
}
