package com.vdhsn.saff.launcher

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

private val latexSymbols = mapOf("rightarrow" to "→", "leftarrow" to "←", "times" to "×", "cdot" to "·")

// The model often wraps these in $...$; the dollars go with them.
private val latexSymbol = Regex("""\$?\\(rightarrow|leftarrow|times|cdot)\$?""")

private val emphasis = Regex("""\*\*(.+?)\*\*|\*(.+?)\*""")

/** [text] with **bold**, *italic*, "- " or "* " bullet lines and a few LaTeX symbols rendered; line breaks stay. */
fun markdown(text: String): AnnotatedString = buildAnnotatedString {
    latexSymbol.replace(text) { latexSymbols.getValue(it.groupValues[1]) }.lines().forEachIndexed { i, line ->
        if (i > 0) append('\n')
        val body = if (line.startsWith("- ") || line.startsWith("* ")) { append("• "); line.drop(2) } else line
        var at = 0
        emphasis.findAll(body).forEach { match ->
            append(body.substring(at, match.range.first))
            val bold = match.groups[1] != null
            withStyle(if (bold) SpanStyle(fontWeight = FontWeight.Bold) else SpanStyle(fontStyle = FontStyle.Italic)) {
                append(if (bold) match.groupValues[1] else match.groupValues[2])
            }
            at = match.range.last + 1
        }
        append(body.substring(at))
    }
}
