package com.kora.mobile.feature.askzana

import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Test

/** Replies are plain text with bold and list lines. */
class AskZanaTextTest {
    @Test fun boldListAndNumberedLinesBecomeText() {
        val text = replyText("**2 customers** owe:\n- Grace: KES 3,450\n* Peter\n1. First\n2) Second\nplain")
        assertEquals("2 customers owe:\n• Grace: KES 3,450\n• Peter\n1. First\n2. Second\nplain", text.text)
        val bold = text.spanStyles.single()
        assertEquals(FontWeight.Bold, bold.item.fontWeight)
        assertEquals("2 customers", text.text.substring(bold.start, bold.end))
    }

    @Test fun textWithoutMarksIsUnchanged() {
        assertEquals("Nothing to mark. 2 * 3 is six.", replyText("Nothing to mark. 2 * 3 is six.").text)
    }
}
