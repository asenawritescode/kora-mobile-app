package com.kora.mobile.domain.records

import com.kora.mobile.domain.model.FieldConstraint
import com.kora.mobile.domain.model.FieldSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldCheckTest {
    private class Case(
        val constraint: FieldConstraint,
        val bad: Any?,
        val good: Any?,
        val kind: FieldProblemKind,
    )

    private val expense = RecordFieldFixtures.fields("a/schema.json")
    private val product = RecordFieldFixtures.fields("b/schema.json")
    private val child = RecordFieldFixtures.fields("b/child-schema.json")

    private fun rule(
        type: String,
        value: String? = null,
        values: List<String> = emptyList(),
        pattern: String? = null,
    ) = FieldConstraint(type, value, values, pattern, message = "m")

    private fun withConstraint(
        constraint: FieldConstraint,
        type: String = "Data",
        reqd: Boolean = false,
    ) = FieldSchema(fieldname = "x", fieldtype = type, reqd = reqd, constraints = listOf(constraint))

    private fun problem(
        field: FieldSchema,
        value: Any?,
    ): FieldProblem? = FieldCheck.check(listOf(field), mapOf("x" to value))["x"]

    @Test
    fun `a blank real form lists every required field and nothing else`() {
        for (fields in listOf(expense, product, child)) {
            val problems = FieldCheck.check(fields, emptyMap())
            val expected = fields.filter { it.reqd && !it.hidden && !it.readOnly }.map { it.fieldname }.toSet()
            assertEquals(expected, problems.keys)
            assertTrue(problems.values.all { it == FieldProblem(FieldProblemKind.Required) })
        }
    }

    @Test
    fun `the real min constraints refuse with their own message`() {
        val amount = expense.first { it.constraints.isNotEmpty() && it.fieldtype == "Currency" }
        val refused = problem(amount.copy(fieldname = "x"), -5)
        assertEquals(FieldProblemKind.TooSmall, refused?.kind)
        assertEquals(amount.constraints.first().message, refused?.message)
        assertEquals(null, problem(amount.copy(fieldname = "x"), "12.50"))
        val price = product.first { it.constraints.isNotEmpty() }.copy(fieldname = "x")
        assertEquals(FieldProblemKind.TooSmall, problem(price, "-1")?.kind)
    }

    @Test
    fun `constraint kinds`() {
        val cases =
            listOf(
                Case(rule("max", value = "10"), 11, 10, FieldProblemKind.TooLarge),
                Case(rule("min_length", value = "3"), "ab", "abc", FieldProblemKind.TooShort),
                Case(rule("max_length", value = "3"), "abcd", "abc", FieldProblemKind.TooLong),
                Case(rule("regex", pattern = "^[A-Z]{2}\\d+$"), "a1", "AB12", FieldProblemKind.WrongFormat),
                Case(rule("pattern", value = "^\\d+$"), "x", "12", FieldProblemKind.WrongFormat),
                Case(rule("one_of", values = listOf("a", "b")), "c", "a", FieldProblemKind.NotAllowed),
                Case(rule("not_one_of", values = listOf("a", "b")), "a", "c", FieldProblemKind.Refused),
            )
        for (case in cases) {
            val f = withConstraint(case.constraint)
            assertEquals(case.constraint.type, FieldProblem(case.kind, "m"), problem(f, case.bad))
            assertEquals(case.constraint.type, null, problem(f, case.good))
        }
    }

    @Test
    fun `constraints that cannot be read or applied are ignored`() {
        assertEquals(null, problem(withConstraint(FieldConstraint("min", value = "oops", message = "m")), 1))
        assertEquals(null, problem(withConstraint(FieldConstraint("regex", pattern = "(", message = "m")), "x"))
        assertEquals(null, problem(withConstraint(FieldConstraint("future_kind", value = "1", message = "m")), "x"))
        assertEquals(null, problem(withConstraint(FieldConstraint("min", value = "5", message = "m")), "abc"))
    }

    @Test
    fun `a condition decides whether the constraint applies`() {
        val f = withConstraint(FieldConstraint("min", value = "5", message = "m", condition = "kind == 'card'"))
        val card = FieldCheck.check(listOf(f), mapOf("x" to 1, "kind" to "card"))
        assertEquals(FieldProblemKind.TooSmall, card["x"]?.kind)
        assertEquals(null, FieldCheck.check(listOf(f), mapOf("x" to 1, "kind" to "cash"))["x"])
        val unreadable = f.copy(constraints = listOf(f.constraints.first().copy(condition = "((")))
        assertEquals(FieldProblemKind.TooSmall, problem(unreadable, 1)?.kind)
    }

    @Test
    fun `empty values, hidden and read-only fields`() {
        val required = withConstraint(FieldConstraint("min", value = "5"), reqd = true)
        for (empty in listOf(null, "", emptyList<Any>())) {
            assertEquals(FieldProblemKind.Required, problem(required, empty)?.kind)
        }
        assertEquals(null, problem(FieldSchema("x", fieldtype = "Check", reqd = true), false))
        assertEquals(null, problem(required.copy(hidden = true), null))
        assertEquals(null, problem(required.copy(readOnly = true), null))
        assertEquals(null, problem(required.copy(computed = "a + b"), null))
        assertEquals(null, problem(required.copy(fieldtype = "Section Break"), null))
        val conditional = FieldSchema("x", mandatoryDependsOn = "kind == 'card'")
        val card = FieldCheck.check(listOf(conditional), mapOf("kind" to "card"))
        assertEquals(FieldProblemKind.Required, card["x"]?.kind)
        assertTrue(FieldCheck.check(listOf(conditional), mapOf("kind" to "cash")).isEmpty())
        val dependent = FieldSchema("x", reqd = true, dependsOn = "kind")
        assertTrue(FieldCheck.check(listOf(dependent), mapOf("kind" to "")).isEmpty())
    }
}
