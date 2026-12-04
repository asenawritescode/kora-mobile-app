package com.kora.mobile.domain.till

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class QuantityQueryTest(
    private val name: String,
    private val text: String,
    private val expected: QuantityQuery,
) {
    @Test
    fun parsesTypedText() {
        assertEquals(name, expected, QuantityQuery.parse(text))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any?>> =
            listOf(
                arrayOf("quantity then one word", "3 unga", QuantityQuery(3, "unga")),
                arrayOf("quantity then words and a number", "3 jogoo 2", QuantityQuery(3, "jogoo 2")),
                arrayOf("bare number is a code", "3", QuantityQuery(null, "3")),
                arrayOf("leading zero is not a quantity", "03 unga", QuantityQuery(null, "03 unga")),
                arrayOf("four digits are not a quantity", "1234 unga", QuantityQuery(null, "1234 unga")),
                arrayOf("three digits are a quantity", "120 unga", QuantityQuery(120, "unga")),
                arrayOf("surrounding spaces are trimmed", "  2   jogoo  ", QuantityQuery(2, "jogoo")),
                arrayOf("no quantity", "jogoo", QuantityQuery(null, "jogoo")),
                arrayOf("empty text", "", QuantityQuery(null, "")),
            )
    }
}
