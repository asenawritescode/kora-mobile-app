package com.kora.mobile.domain.records

import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.FieldSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.util.Locale

private val KES = Currency("KES", 2)

private fun field(fieldtype: String) = FieldSchema("f", fieldtype = fieldtype)

@RunWith(Parameterized::class)
class FieldDisplayTableTest(
    private val name: String,
    private val fieldtype: String,
    private val value: Any?,
    private val expected: Shown,
) {
    @Test
    fun showsValueForFieldType() {
        assertEquals(name, expected, FieldDisplay.display(field(fieldtype), value, KES, Locale.US))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any?>> =
            listOf(
                arrayOf("currency is major units with code", "Currency", 1300, Shown.Text("KES 1,300.00")),
                arrayOf("currency keeps cents", "Currency", 4.5, Shown.Text("KES 4.50")),
                arrayOf("float keeps its decimals", "Float", 300.5, Shown.Text("300.5")),
                arrayOf("float groups thousands", "Float", 1300.0, Shown.Text("1,300")),
                arrayOf("float with trailing zeros", "Float", "1.000", Shown.Text("1")),
                arrayOf("int is grouped", "Int", 1234567, Shown.Text("1,234,567")),
                arrayOf("int zero", "Int", 0, Shown.Text("0")),
                arrayOf("date in the device's medium format", "Date", "2026-12-04", Shown.Text("Dec 4, 2026")),
                arrayOf("bad date is shown as stored", "Date", "not a date", Shown.Text("not a date")),
                arrayOf("check true", "Check", true, Shown.YesNo(true)),
                arrayOf("check zero is no", "Check", 0, Shown.YesNo(false)),
                arrayOf("check string one is yes", "Check", "1", Shown.YesNo(true)),
                arrayOf("link shows the stored name", "Link", "CURR-0001", Shown.Text("CURR-0001")),
                arrayOf("user shows the stored name", "User", "usr_fixture", Shown.Text("usr_fixture")),
                arrayOf("select shows its option", "Select", "Cash", Shown.Text("Cash")),
                arrayOf("text is shown as written", "Text", "two\nlines", Shown.Text("two\nlines")),
                arrayOf(
                    "attach image shows its path",
                    "Attach Image",
                    "sites/x/files/a.png",
                    Shown.Image("sites/x/files/a.png"),
                ),
                arrayOf("null is empty", "Data", null, Shown.Empty),
                arrayOf("blank is empty", "Data", "   ", Shown.Empty),
                arrayOf("layout has no value", "Section Break", "anything", Shown.Empty),
                arrayOf("table is not a single value", "Table", listOf("row"), Shown.Empty),
                arrayOf("unknown type shows its text", "Future Type", 7, Shown.Text("7")),
            )
    }
}

class FieldDisplayDateTimeTest {
    @Test
    fun datetimeWithoutOffsetKeepsItsWallClock() {
        val shown = FieldDisplay.display(field("Datetime"), "2026-12-04 10:30:00", KES, Locale.US) as Shown.Text
        assertTrue(shown.text, shown.text.startsWith("Dec 4, 2026"))
    }

    @Test
    fun unparsableDatetimeIsShownAsStored() {
        assertEquals(Shown.Text("soon"), FieldDisplay.display(field("Datetime"), "soon", KES, Locale.US))
    }
}
