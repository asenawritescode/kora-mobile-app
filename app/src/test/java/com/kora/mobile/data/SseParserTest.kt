package com.kora.mobile.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SseParserTest {
    private fun events(vararg lines: String): List<String> {
        val parser = SseParser()
        return lines.mapNotNull(parser::feed)
    }

    @Test fun `an event is handed back at the blank line and other fields are ignored`() {
        val result = events("event: change", "id: 7", "data: {\"a\":1}", "", ": comment", "data: two", "")
        assertEquals(listOf("{\"a\":1}", "two"), result)
    }

    @Test fun `several data lines are joined and a blank line alone gives nothing`() {
        assertEquals(listOf("a\nb"), events("", "data: a", "data:b", ""))
    }
}
