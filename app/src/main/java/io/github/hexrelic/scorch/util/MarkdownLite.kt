package io.github.hexrelic.scorch.util

/**
 * The small part of Markdown the legal documents use: headings, paragraphs, lists, tables,
 * fenced code, rules, and bold, italic, code and links inline. Plain text files (the GPL) go
 * through [plain] instead. Android-free so it can be unit tested.
 */
object MarkdownLite {

    sealed interface Block
    data class Heading(val level: Int, val text: String, val anchor: String) : Block
    data class Paragraph(val text: String) : Block
    data class Item(val marker: String, val text: String) : Block
    data class Table(val header: List<String>?, val rows: List<List<String>>) : Block
    data class Code(val text: String) : Block
    data object Rule : Block

    data class Span(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val code: Boolean = false,
        val link: String? = null,
    )

    private val heading = Regex("^(#{1,6})\\s+(.*?)\\s*#*$")
    private val bullet = Regex("^\\s{0,3}[-*+]\\s+(.*)$")
    private val ordered = Regex("^\\s{0,3}(\\d{1,3})[.)]\\s+(.*)$")
    private val rule = Regex("^\\s{0,3}([-*_])(\\s*\\1){2,}\\s*$")
    private val tableSeparator = Regex("^\\s*\\|?\\s*:?-{3,}:?\\s*(\\|\\s*:?-{3,}:?\\s*)*\\|?\\s*$")

    fun parse(markdown: String): List<Block> {
        val lines = markdown.replace("\r\n", "\n").split('\n')
        val out = mutableListOf<Block>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            when {
                line.isBlank() -> i++
                line.trimStart().startsWith("```") -> {
                    val body = StringBuilder()
                    i++
                    while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                        body.appendLine(lines[i])
                        i++
                    }
                    i++ // closing fence
                    out += Code(body.toString().trimEnd('\n'))
                }
                heading.matches(line) -> {
                    val m = heading.find(line)!!
                    val text = m.groupValues[2]
                    out += Heading(m.groupValues[1].length, text, slug(text))
                    i++
                }
                rule.matches(line) -> {
                    out += Rule
                    i++
                }
                line.trimStart().startsWith("|") -> {
                    val rows = mutableListOf<List<String>>()
                    var sawSeparator = false
                    while (i < lines.size && lines[i].trimStart().startsWith("|")) {
                        if (tableSeparator.matches(lines[i])) sawSeparator = true else rows += cells(lines[i])
                        i++
                    }
                    val header = if (sawSeparator && rows.isNotEmpty()) rows.removeAt(0) else null
                    out += Table(header?.takeIf { cells -> cells.any { it.isNotBlank() } }, rows)
                }
                bullet.matches(line) || ordered.matches(line) -> {
                    val marker: String
                    val first: String
                    val b = bullet.find(line)
                    if (b != null) {
                        marker = "•"
                        first = b.groupValues[1]
                    } else {
                        val o = ordered.find(line)!!
                        marker = o.groupValues[1] + "."
                        first = o.groupValues[2]
                    }
                    val text = StringBuilder(first)
                    i++
                    // Indented continuation lines belong to the item.
                    while (i < lines.size && lines[i].isNotBlank() && lines[i].startsWith("  ") &&
                        !bullet.matches(lines[i]) && !ordered.matches(lines[i])
                    ) {
                        text.append(' ').append(lines[i].trim())
                        i++
                    }
                    out += Item(marker, text.toString())
                }
                else -> {
                    val text = StringBuilder(line.trim())
                    i++
                    while (i < lines.size && startsParagraphContinuation(lines[i])) {
                        text.append(' ').append(lines[i].trim())
                        i++
                    }
                    out += Paragraph(text.toString())
                }
            }
        }
        return out
    }

    private fun startsParagraphContinuation(line: String): Boolean =
        line.isNotBlank() && !heading.matches(line) && !bullet.matches(line) &&
            !ordered.matches(line) && !line.trimStart().startsWith("|") &&
            !line.trimStart().startsWith("```") && !rule.matches(line)

    private fun cells(line: String): List<String> {
        var s = line.trim()
        if (s.startsWith("|")) s = s.substring(1)
        if (s.endsWith("|")) s = s.substring(0, s.length - 1)
        return s.split('|').map { it.trim() }
    }

    /**
     * A plain text document such as the GPL: paragraphs separated by blank lines, reflowed.
     * Centred lines become headings, as do short single-line paragraphs ("0. Definitions."),
     * and paragraphs indented by four spaces (the sample notices) stay as written.
     */
    fun plain(text: String): List<Block> {
        val paragraphs = text.replace("\r\n", "\n").split(Regex("\n\\s*\n"))
        return paragraphs.mapNotNull { p ->
            val lines = p.split('\n').filter { it.isNotBlank() }
            val indent = lines.minOfOrNull { line -> line.takeWhile { it == ' ' }.length } ?: 0
            when {
                lines.isEmpty() -> null
                // Centred titles ("GNU GENERAL PUBLIC LICENSE", "Preamble").
                indent >= 12 -> lines.joinToString(", ") { it.trim() }.let { Heading(2, it, slug(it)) }
                indent >= 4 -> Code(lines.joinToString("\n") { it.drop(4) })
                lines.size == 1 && lines[0].trim().length <= 60 && !lines[0].trim().endsWith(",") -> {
                    val t = lines[0].trim()
                    Heading(3, t, slug(t))
                }
                else -> Paragraph(lines.joinToString(" ") { it.trim() })
            }
        }
    }

    /** GitHub's heading anchors: lower case, punctuation dropped, spaces to hyphens. */
    fun slug(text: String): String {
        val visible = inline(text).joinToString("") { it.text }
        return visible.lowercase()
            .filter { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '_' }
            .replace(' ', '-')
    }

    private val autolink = Regex("https?://[^\\s)<>]+[^\\s)<>.,;:!?]")

    fun inline(text: String): List<Span> {
        val out = mutableListOf<Span>()
        val plain = StringBuilder()
        var bold = false
        var italic = false

        fun flush() {
            if (plain.isEmpty()) return
            // Bare URLs in running text become links too.
            val s = plain.toString()
            var last = 0
            for (m in autolink.findAll(s)) {
                if (m.range.first > last) out += Span(s.substring(last, m.range.first), bold, italic)
                out += Span(m.value, bold, italic, link = m.value)
                last = m.range.last + 1
            }
            if (last < s.length) out += Span(s.substring(last), bold, italic)
            plain.clear()
        }

        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == '\\' && i + 1 < text.length && text[i + 1] in "\\`*_[]()#|!" -> {
                    plain.append(text[i + 1])
                    i += 2
                }
                text.startsWith("**", i) -> {
                    flush()
                    bold = !bold
                    i += 2
                }
                c == '*' && (italic || (i + 1 < text.length && !text[i + 1].isWhitespace())) -> {
                    flush()
                    italic = !italic
                    i++
                }
                c == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end < 0) {
                        plain.append(c)
                        i++
                    } else {
                        flush()
                        out += Span(text.substring(i + 1, end), bold, italic, code = true)
                        i = end + 1
                    }
                }
                c == '[' -> {
                    val close = text.indexOf("](", i + 1)
                    val end = if (close > 0) text.indexOf(')', close + 2) else -1
                    if (close < 0 || end < 0) {
                        plain.append(c)
                        i++
                    } else {
                        flush()
                        val label = text.substring(i + 1, close)
                        val target = text.substring(close + 2, end)
                        inline(label).forEach { out += it.copy(bold = it.bold || bold, italic = it.italic || italic, link = target) }
                        i = end + 1
                    }
                }
                else -> {
                    plain.append(c)
                    i++
                }
            }
        }
        flush()
        return out
    }
}
