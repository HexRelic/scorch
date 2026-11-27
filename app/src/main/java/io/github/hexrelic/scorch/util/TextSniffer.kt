package io.github.hexrelic.scorch.util

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/** Decides whether a file's first bytes are text, and makes them safe to put on screen. */
object TextSniffer {

    fun looksLikeText(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        if (bytes.any { it == 0.toByte() }) return false
        // A multi-byte character may be cut at the end of the sample: ignore up to 3 bytes there.
        val strict = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val decoded = (0..minOf(3, bytes.size - 1)).firstNotNullOfOrNull { cut ->
            try {
                strict.reset().decode(ByteBuffer.wrap(bytes, 0, bytes.size - cut)).toString()
            } catch (_: CharacterCodingException) {
                null
            }
        } ?: return false
        val control = decoded.count { it.isISOControl() && it != '\n' && it != '\r' && it != '\t' }
        return control * 100 <= decoded.length * 2
    }

    /**
     * Decoded text with control characters shown as "·" and the Unicode direction overrides
     * removed, so a file cannot make its preview read differently from its bytes.
     */
    fun printable(bytes: ByteArray): String {
        val text = String(bytes, Charsets.UTF_8)
        val out = StringBuilder(text.length)
        for (c in text) {
            when {
                c == '\n' || c == '\t' -> out.append(c)
                c == '\r' -> Unit
                c in '\u202A'..'\u202E' || c in '\u2066'..'\u2069' -> Unit
                c.isISOControl() -> out.append('·')
                else -> out.append(c)
            }
        }
        return out.toString()
    }

    /**
     * A file name with its invisible characters spelled out, for the preview popup. Direction
     * overrides can make "cod.exe" display as "exe.doc"; zero width characters can make two
     * names look identical. Shown here as <U+202E> and the like.
     */
    fun visibleName(name: String): String {
        val out = StringBuilder(name.length)
        for (c in name) {
            val invisible = c in '\u202A'..'\u202E' || c in '\u2066'..'\u2069' ||
                c in '\u200B'..'\u200F' || c == '\uFEFF' || c == '\u00AD' || c.isISOControl()
            if (invisible) out.append("<U+%04X>".format(c.code)) else out.append(c)
        }
        return out.toString()
    }
}
