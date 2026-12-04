package com.kora.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class PhoneNumberParseTest(
    private val name: String,
    private val raw: String,
    private val country: PhoneCountry,
    private val expected: String?,
) {
    @Test
    fun parsesToInternationalForm() {
        assertEquals(name, expected, PhoneNumber.parse(raw, country)?.international)
    }

    companion object {
        private val local = PhoneCountry(dialCode = "254", trunkPrefix = "0", nationalDigits = 9)
        private val noTrunk = PhoneCountry(dialCode = "1", trunkPrefix = "", nationalDigits = 10)

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any?>> =
            listOf(
                arrayOf("local with trunk prefix", "0712 345 678", local, "+254712345678"),
                arrayOf("national digits only", "712345678", local, "+254712345678"),
                arrayOf("international", "+254712345678", local, "+254712345678"),
                arrayOf("international with spaces and dashes", "+254 712-345-678", local, "+254712345678"),
                arrayOf("international with trunk prefix", "+254 0712345678", local, "+254712345678"),
                arrayOf("brackets and dots ignored", "(0712) 345.678", local, "+254712345678"),
                arrayOf("too short", "0712345", local, null),
                arrayOf("too long", "07123456789", local, null),
                arrayOf("other dial code", "+255712345678", local, null),
                arrayOf("letters", "07a2345678", local, null),
                arrayOf("empty", "", local, null),
                arrayOf("no trunk prefix, local form", "2025550123", noTrunk, "+12025550123"),
                arrayOf("no trunk prefix, international", "+1 202 555 0123", noTrunk, "+12025550123"),
                arrayOf("no trunk prefix, wrong code", "+44 20 7946 0958", noTrunk, null),
            )
    }
}

class PhoneNumberNationalTest {
    @Test
    fun nationalPartDropsTheDialCode() {
        val country = PhoneCountry(dialCode = "254", trunkPrefix = "0", nationalDigits = 9)
        val number = PhoneNumber.parse("0712 345 678", country)
        assertEquals("712345678", number?.national(country))
    }

    @Test
    fun rejectsInvalidCountries() {
        assertNull(runCatching { PhoneCountry("", "0", 9) }.getOrNull())
        assertNull(runCatching { PhoneCountry("25a", "0", 9) }.getOrNull())
        assertNull(runCatching { PhoneCountry("254", "0", 0) }.getOrNull())
    }
}
