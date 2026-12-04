package com.kora.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkspaceCurrencyTest {
    private data class Case(
        val name: String,
        val code: String,
        val decimals: Int?,
        val expected: Currency?,
    )

    private val cases =
        listOf(
            Case("two decimals", "KES", 2, Currency("KES", 2)),
            Case("no decimals", "UGX", 0, Currency("UGX", 0)),
            Case("three decimals", "KWD", 3, Currency("KWD", 3)),
            Case("blank code", "", 2, null),
            Case("lower case code", "kes", 2, null),
            Case("two letter code", "KE", 2, null),
            Case("four letter code", "KESS", 2, null),
            Case("digits in code", "K3S", 2, null),
            Case("missing decimals", "KES", null, null),
            Case("negative decimals", "KES", -1, null),
            Case("too many decimals", "KES", 4, null),
        )

    @Test
    fun settingsMapToCurrencyOrNull() {
        for (case in cases) {
            assertEquals(case.name, case.expected, currencyFromSettings(case.code, case.decimals))
        }
    }
}
