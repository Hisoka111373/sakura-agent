package com.sakura.agent

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/** Tiny, safe markdown for chat bubbles: **bold**, *italic*, `code`, ``` blocks, headings and bullets. */
object MarkdownLite {
    private val inline = Regex("""\*\*(.+?)\*\*|`([^`\n]+)`|(?<![\*\w])\*(?=\S)([^*\n]+?)(?<=\S)\*(?![\*\w])""")

    /** Plain-text normalisation of block-level markers (also unit-tested). */
    fun lineText(line: String): String = when {
        Regex("""^\s*[-*]\s+""").containsMatchIn(line) -> "• " + line.replaceFirst(Regex("""^\s*[-*]\s+"""), "")
        Regex("""^#{1,6}\s+""").containsMatchIn(line) -> line.replaceFirst(Regex("""^#{1,6}\s+"""), "")
        else -> line
    }

    fun annotate(text: String): AnnotatedString = buildAnnotatedString {
        var inCode = false
        val lines = text.split('\n')
        lines.forEachIndexed { index, raw ->
            if (raw.trimStart().startsWith("```")) { inCode = !inCode }
            else if (inCode) {
                pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x33FFFFFF)))
                append(raw); pop()
                if (index < lines.lastIndex) append('\n')
            } else {
                val heading = Regex("""^#{1,6}\s+""").containsMatchIn(raw)
                val line = lineText(raw)
                if (heading) pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                var last = 0
                for (m in inline.findAll(line)) {
                    append(line.substring(last, m.range.first))
                    when {
                        m.groups[1] != null -> { pushStyle(SpanStyle(fontWeight = FontWeight.Bold)); append(m.groupValues[1]); pop() }
                        m.groups[2] != null -> { pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x33FFFFFF))); append(m.groupValues[2]); pop() }
                        else -> { pushStyle(SpanStyle(fontStyle = FontStyle.Italic)); append(m.groupValues[3]); pop() }
                    }
                    last = m.range.last + 1
                }
                append(line.substring(last))
                if (heading) pop()
                if (index < lines.lastIndex) append('\n')
            }
        }
    }
}
