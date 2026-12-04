package com.kora.mobile.feature.records.form

import com.kora.mobile.domain.model.FieldSchema
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FieldValuesTest {
    private fun field(
        type: String,
        options: String? = null,
    ) = FieldSchema("f", "F", type, options = options)

    @Test fun choicesAreTheListedLinesOnly() {
        assertEquals(listOf("Cash", "Card"), FieldValues.choices(field("Select", "Cash\n Card \n\n")))
        assertTrue(FieldValues.isChoice(field("Select")))
        assertTrue(FieldValues.isChoice(field("Data", "A\nB")))
        assertFalse(FieldValues.isChoice(field("Data", "single")))
        assertFalse(FieldValues.isChoice(field("Link", "A\nB")))
    }

    @Test fun numbersShowWithoutATrailingZero() {
        assertEquals("1300", FieldValues.text(field("Currency"), 1300.0))
        assertEquals("1.5", FieldValues.text(field("Float"), "1.50"))
        assertEquals("0", FieldValues.text(field("Float"), 0.0))
        assertEquals("", FieldValues.text(field("Int"), null))
        assertEquals("Fixture", FieldValues.text(field("Data"), "Fixture"))
    }

    @Test fun typingANumberKeepsOnlyWhatIsANumber() {
        assertEquals("12", FieldValues.typedNumber(field("Int"), "1a2"))
        assertEquals("12", FieldValues.typedNumber(field("Int"), "1.2"))
        assertEquals("1.25", FieldValues.typedNumber(field("Float"), "1.2.5"))
        assertEquals("-3.5", FieldValues.typedNumber(field("Percent"), "-3.5"))
        assertEquals("", FieldValues.typedNumber(field("Float"), "x"))
    }

    @Test fun checksReadTheEnginesForms() {
        assertTrue(FieldValues.checked(true))
        assertTrue(FieldValues.checked(1))
        assertTrue(FieldValues.checked("true"))
        assertFalse(FieldValues.checked(0))
        assertFalse(FieldValues.checked(null))
    }

    @Test fun aRecordsJsonBecomesPlainFormValues() {
        val json =
            JSONObject(
                """{"payee":"A","recorded_by":null,"prices":[{"name":"X","price":1.5,"note":null}]}""",
            )
        val values = FieldValues.fromJson(json)
        assertEquals("A", values["payee"])
        assertTrue(values.containsKey("recorded_by"))
        assertNull(values["recorded_by"])
        val rows = values["prices"] as List<*>
        assertEquals(mapOf("name" to "X", "price" to 1.5, "note" to null), rows.single())
    }

    @Test fun blankMeansNothingTypedOrAnEmptyList() {
        assertTrue(FieldValues.isBlank(null))
        assertTrue(FieldValues.isBlank("  "))
        assertTrue(FieldValues.isBlank(emptyList<Any>()))
        assertFalse(FieldValues.isBlank(0))
    }
}
