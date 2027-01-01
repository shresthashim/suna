package com.suna.player.data

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Enforce the limit on encoded bytes, before opening an output document or decoding input. */
internal class DocumentBuffer(private val limit: Int) : ByteArrayOutputStream() {
    override fun write(bytes: ByteArray, off: Int, len: Int) {
        require(len <= limit - size())
        super.write(bytes, off, len)
    }

    override fun write(value: Int) {
        require(size() < limit)
        super.write(value)
    }

    fun text(strict: Boolean): String =
        buf.decodeToString(endIndex = size(), throwOnInvalidSequence = strict).removePrefix("\uFEFF")
}

/** The caller owns the stream. A broken provider returning zero bytes must not spin forever. */
internal fun InputStream.readDocumentText(limit: Int, strict: Boolean = false): String {
    val content = DocumentBuffer(limit)
    val buffer = ByteArray(8192)
    while (true) {
        val n = read(buffer)
        if (n < 0) break
        check(n > 0)
        content.write(buffer, 0, n)
    }
    return content.text(strict)
}
