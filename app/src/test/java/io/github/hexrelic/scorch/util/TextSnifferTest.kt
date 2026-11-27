package io.github.hexrelic.scorch.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextSnifferTest {

    @Test
    fun textIsTextAndBinaryIsNot() {
        assertTrue(TextSniffer.looksLikeText("{\"a\": 1}\n".toByteArray()))
        assertTrue(TextSniffer.looksLikeText("Grüße, ünïcödé".toByteArray()))
        assertFalse(TextSniffer.looksLikeText(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x00, 0x14)))
        assertFalse(TextSniffer.looksLikeText(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())))
    }

    @Test
    fun aCharacterCutAtTheEndOfTheSampleIsStillText() {
        val bytes = "abc ü".toByteArray()
        assertTrue(TextSniffer.looksLikeText(bytes.copyOf(bytes.size - 1)))
    }

    @Test
    fun printableDropsDirectionOverridesAndShowsControls() {
        assertEquals("abc\tx·y", TextSniffer.printable("a\u202Ebc\tx\u0007y\r".toByteArray()))
    }

    @Test
    fun visibleNameSpellsOutHiddenCharacters() {
        // Displays as "invoicefdp.exe" reversed into "invoiceexe.pdf" in most file managers.
        assertEquals("invoice<U+202E>fdp.exe", TextSniffer.visibleName("invoice\u202Efdp.exe"))
        assertEquals("a<U+200B>b", TextSniffer.visibleName("a\u200Bb"))
        assertEquals("plain name.txt", TextSniffer.visibleName("plain name.txt"))
    }
}
