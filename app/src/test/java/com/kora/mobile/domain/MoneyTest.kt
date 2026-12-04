package com.kora.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class MoneyFormatTest(
    private val name: String,
    private val minor: Long,
    private val currency: Currency,
    private val expected: String,
) {
    @Test
    fun formatsFromCodeAndDecimals() {
        assertEquals(name, expected, Money(minor).format(currency))
    }

    companion object {
        private val twoPlaces = Currency("KES", 2)

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any?>> =
            listOf(
                arrayOf("zero", 0L, twoPlaces, "KES 0.00"),
                arrayOf("cents are padded", 5L, twoPlaces, "KES 0.05"),
                arrayOf("thousands are grouped", 125_050L, twoPlaces, "KES 1,250.50"),
                arrayOf("millions are grouped", 123_456_789_00L, twoPlaces, "KES 123,456,789.00"),
                arrayOf("negative keeps its sign", -150L, twoPlaces, "-KES 1.50"),
                arrayOf("no decimals", 1_250L, Currency("UGX", 0), "UGX 1,250"),
                arrayOf("three decimals", 1_234L, Currency("KWD", 3), "KWD 1.234"),
                arrayOf("unknown currency is plain", 98_500L, Currency.PLAIN, "985.00"),
            )
    }
}

class CurrencyTest {
    @Test
    fun rejectsBlankCodeAndOutOfRangeDecimals() {
        assertThrows(IllegalArgumentException::class.java) { Currency(" ", 2) }
        assertThrows(IllegalArgumentException::class.java) { Currency("KES", -1) }
        assertThrows(IllegalArgumentException::class.java) { Currency("KES", 4) }
    }
}
