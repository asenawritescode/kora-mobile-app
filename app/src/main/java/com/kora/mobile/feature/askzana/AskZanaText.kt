package com.kora.mobile.feature.askzana

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

private val BULLET = Regex("""^\s*[-*]\s+""")
private val NUMBERED = Regex("""^\s*(\d+)[.)]\s+""")
private val BOLD = Regex("""\*\*(.+?)\*\*""")

/**
 * A reply as plain text with the two marks Zana uses: `**bold**` becomes bold and list lines (`- `, `* `, `1. `)
 * start with a bullet or their number. Everything else is shown as written.
 */
internal fun replyText(markdown: String): AnnotatedString =
    buildAnnotatedString {
        markdown.lines().forEachIndexed { index, line ->
            if (index > 0) append('\n')
            val number = NUMBERED.find(line)
            val body =
                when {
                    BULLET.containsMatchIn(line) -> "• " + line.replace(BULLET, "")
                    number != null -> "${number.groupValues[1]}. " + line.replace(NUMBERED, "")
                    else -> line
                }
            appendBold(body)
        }
    }

private fun AnnotatedString.Builder.appendBold(line: String) {
    var from = 0
    for (match in BOLD.findAll(line)) {
        append(line.substring(from, match.range.first))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(match.groupValues[1]) }
        from = match.range.last + 1
    }
    append(line.substring(from))
}
