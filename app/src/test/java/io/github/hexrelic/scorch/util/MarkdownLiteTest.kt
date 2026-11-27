package io.github.hexrelic.scorch.util

import io.github.hexrelic.scorch.util.MarkdownLite.Code
import io.github.hexrelic.scorch.util.MarkdownLite.Heading
import io.github.hexrelic.scorch.util.MarkdownLite.Item
import io.github.hexrelic.scorch.util.MarkdownLite.Paragraph
import io.github.hexrelic.scorch.util.MarkdownLite.Table
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownLiteTest {

    @Test
    fun blocks() {
        val md = """
            # Title

            First line
            joined line.

            - 🟢 [In short](#in-short)
            - two
              continued
            1. numbered

            | | |
            |---|---|
            | Owner | HexRelic |

            ```text
            raw *text*
            ```
        """.trimIndent()
        val blocks = MarkdownLite.parse(md)
        assertEquals(Heading(1, "Title", "title"), blocks[0])
        assertEquals(Paragraph("First line joined line."), blocks[1])
        assertEquals(Item("•", "🟢 [In short](#in-short)"), blocks[2])
        assertEquals(Item("•", "two continued"), blocks[3])
        assertEquals(Item("1.", "numbered"), blocks[4])
        val table = blocks[5] as Table
        assertNull(table.header)
        assertEquals(listOf(listOf("Owner", "HexRelic")), table.rows)
        assertEquals(Code("raw *text*"), blocks[6])
    }

    @Test
    fun anchorsMatchGitHub() {
        assertEquals("cosa-fa-lapp-sul-telefono", MarkdownLite.slug("Cosa fa l'app sul telefono"))
        assertEquals("gratuità", MarkdownLite.slug("Gratuità"))
        assertEquals("libraries-under-apache-20", MarkdownLite.slug("Libraries under Apache-2.0"))
        assertEquals("legge-applicabile-e-foro-competente", MarkdownLite.slug("Legge applicabile e foro competente"))
    }

    @Test
    fun inlineStylesAndLinks() {
        val spans = MarkdownLite.inline("Use **Settings, Legal** and `code`, see [GPL](../../LICENSE) or https://www.garanteprivacy.it.")
        assertTrue(spans.any { it.bold && it.text == "Settings, Legal" })
        assertTrue(spans.any { it.code && it.text == "code" })
        assertTrue(spans.any { it.link == "../../LICENSE" && it.text == "GPL" })
        // The trailing full stop is not part of the bare link.
        assertTrue(spans.any { it.link == "https://www.garanteprivacy.it" })
        assertEquals(
            "Use Settings, Legal and code, see GPL or https://www.garanteprivacy.it.",
            spans.joinToString("") { it.text },
        )
    }

    @Test
    fun plainTextLicense() {
        val text = listOf(
            "                    GNU GENERAL PUBLIC LICENSE",
            "                       Version 3, 29 June 2007",
            "",
            "  0. Definitions.",
            "",
            "  \"This License\" refers to version 3",
            "of the GNU General Public License.",
            "",
            "    <one line to give the program's name>",
            "    Copyright (C) <year>  <name of author>",
        ).joinToString("\n")
        val blocks = MarkdownLite.plain(text)
        assertEquals("GNU GENERAL PUBLIC LICENSE, Version 3, 29 June 2007", (blocks[0] as Heading).text)
        assertEquals(Heading(3, "0. Definitions.", "0-definitions"), blocks[1])
        assertEquals(Paragraph("\"This License\" refers to version 3 of the GNU General Public License."), blocks[2])
        assertEquals(Code("<one line to give the program's name>\nCopyright (C) <year>  <name of author>"), blocks[3])
    }
}
