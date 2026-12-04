package com.kora.mobile.domain.records

import com.kora.mobile.domain.model.FieldSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class FormRulesTest {
    private val now = ZonedDateTime.of(2026, 12, 4, 10, 15, 42, 0, ZoneId.of("UTC"))
    private val expense = RecordFieldFixtures.fields("a/schema.json")
    private val product = RecordFieldFixtures.fields("b/schema.json")

    private fun field(
        name: String,
        type: String = "Data",
        default: String? = null,
        options: String? = null,
        reqd: Boolean = false,
    ) = FieldSchema(fieldname = name, fieldtype = type, defaultValue = default, options = options, reqd = reqd)

    private fun named(
        fields: List<FieldSchema>,
        name: String,
    ) = fields.first { it.fieldname == name }

    @Test
    fun `initial values follow the real schemas`() {
        val values = FormRules.initialValues(expense, now)
        assertEquals("2026-12-04", values[named(expense, "expense_date").fieldname])
        val methodField = expense.first { it.fieldtype == "Select" && it.defaultValue == "Cash" }
        assertEquals("Cash", values[methodField.fieldname])
        val firstOption = expense.first { it.fieldtype == "Select" && it.reqd }
        assertEquals(firstOption.options!!.lines().first(), values[firstOption.fieldname])
        assertEquals(1.0, values[expense.first { it.defaultValue == "1" }.fieldname])
    }

    @Test
    fun `initial values skip layout fields and fields with no default`() {
        val values = FormRules.initialValues(product + field("sb", "Section Break", default = "x"), now)
        assertFalse(values.containsKey("sb"))
        val blank = product.filter { it.defaultValue.isNullOrEmpty() && !it.reqd }
        blank.forEach { assertFalse(values.containsKey(it.fieldname)) }
    }

    @Test
    fun `configured defaults by type`() {
        val cases =
            listOf(
                field("a", "Date", default = "today") to "2026-12-04",
                field("b", "Date", default = "__today__") to "2026-12-04",
                field("c", "Datetime", default = "Now") to "2026-12-04T10:15:00Z",
                field("d", "Datetime") to "2026-12-04T10:15:00Z",
                field("e", "Check", default = "1") to true,
                field("f", "Check", default = "false") to false,
                field("g", "Int", default = "7") to 7L,
                field("h", "Float", default = "2.5") to 2.5,
                field("i", "Percent", default = "oops") to "oops",
                field("j", "Data", default = "hi") to "hi",
                field("k", "Select", options = "x\n y\n", reqd = true) to "x",
                field("l", "Select", options = "x\ny") to null,
                field("m", "Data", options = "plain", reqd = true) to null,
            )
        for ((f, expected) in cases) {
            assertEquals(f.fieldname, expected, FormRules.initialValues(listOf(f), now)[f.fieldname])
        }
    }

    @Test
    fun `visible follows hidden and depends_on`() {
        val cases =
            listOf(
                Triple(field("x").copy(hidden = true), emptyMap<String, Any?>(), false),
                Triple(field("x"), emptyMap(), true),
                Triple(field("x").copy(dependsOn = "kind"), mapOf("kind" to "a"), true),
                Triple(field("x").copy(dependsOn = "kind"), mapOf("kind" to ""), false),
                Triple(field("x").copy(dependsOn = "!kind"), mapOf("kind" to ""), true),
                Triple(field("x").copy(dependsOn = "eval:doc.kind == 'a'"), mapOf("kind" to "a"), true),
                Triple(field("x").copy(dependsOn = "kind != 'a'"), mapOf("kind" to "a"), false),
                Triple(field("x").copy(dependsOn = "qty > 2"), mapOf("qty" to 3), true),
                Triple(field("x").copy(dependsOn = "qty <= 2"), mapOf("qty" to "3"), false),
                Triple(field("x").copy(dependsOn = "qty >= 2, kind"), mapOf("qty" to 2, "kind" to ""), false),
                Triple(field("x").copy(dependsOn = "paid == 1"), mapOf("paid" to true), true),
                Triple(field("x").copy(dependsOn = "paid == false"), mapOf("paid" to 0), true),
            )
        for ((f, values, expected) in cases) {
            assertEquals("${f.dependsOn} $values", expected, FormRules.visible(f, values))
        }
    }

    @Test
    fun `an expression it cannot read means visible and not required`() {
        val unreadable = listOf("(a || b)", "a == 1 && b", "foo(bar)", "a === 1")
        for (expression in unreadable) {
            val f = field("x").copy(dependsOn = expression, mandatoryDependsOn = expression)
            assertTrue(expression, FormRules.visible(f, mapOf("a" to 0)))
            assertFalse(expression, FormRules.required(f, mapOf("a" to 0)))
        }
    }

    @Test
    fun `required follows reqd and mandatory_depends_on`() {
        assertTrue(FormRules.required(field("x", reqd = true), emptyMap()))
        val f = field("x").copy(mandatoryDependsOn = "kind == 'card'")
        assertTrue(FormRules.required(f, mapOf("kind" to "card")))
        assertFalse(FormRules.required(f, mapOf("kind" to "cash")))
        assertFalse(FormRules.required(f, emptyMap()))
        assertTrue(expense.any { FormRules.required(it, emptyMap()) })
        assertTrue(product.any { FormRules.required(it, emptyMap()) })
    }

    @Test
    fun `editable by read-only, create and computed`() {
        val computed = expense.first { !it.computed.isNullOrBlank() }
        assertFalse(FormRules.editable(computed, isNew = true))
        assertFalse(FormRules.editable(computed.copy(computed = null), isNew = false))
        val readOnly = expense.first { it.readOnly && it.computed.isNullOrBlank() }
        assertFalse(FormRules.editable(readOnly, isNew = true))
        assertTrue(FormRules.editable(readOnly.copy(editableOnCreate = true), isNew = true))
        assertFalse(FormRules.editable(readOnly.copy(editableOnCreate = true), isNew = false))
        assertTrue(FormRules.editable(expense.first { !it.readOnly && it.computed.isNullOrBlank() }, isNew = false))
        assertFalse(FormRules.editable(field("sb", "Column Break"), isNew = true))
    }

    @Test
    fun `supported lists the types of both real schemas and blocks required unknown types`() {
        assertTrue(FormRules.supported(expense))
        assertTrue(FormRules.supported(product))
        val signature = field("sig", "Signature")
        assertTrue(FormRules.supported(listOf(signature)))
        assertTrue(FormRules.supported(listOf(signature.copy(readOnly = true, reqd = true))))
        assertFalse(FormRules.supported(listOf(signature.copy(reqd = true))))
        val blocking = FormRules.unsupportedRequired(expense + signature.copy(reqd = true))
        assertEquals(listOf("sig"), blocking.map { it.fieldname })
        assertTrue(FormRules.supported(listOf(field("sb", "Section Break", reqd = true))))
        assertNull(FormRules.initialValues(listOf(signature), now)["sig"])
    }
}
