package com.kora.mobile.domain.records

import com.kora.mobile.core.network.decodeError
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Maps the Engine's real save refusals (R0 fixtures) onto the form they came from. */
@RunWith(RobolectricTestRunner::class)
class SaveFailureTest {
    private data class Form(
        val doctype: String,
        val fieldNames: Set<String>,
        val tableByChild: Map<String, String>,
    )

    private fun read(path: String): JSONObject {
        val text = checkNotNull(javaClass.getResource("/records/$path")) { "missing records/$path" }.readText()
        return JSONObject(text)
    }

    /** The form a schema fixture describes: its own fields and the Table fields that hold child rows. */
    private fun form(schemaPath: String): Form {
        val doctype = read(schemaPath).getJSONObject("data").getJSONObject("doctype")
        val fields = doctype.getJSONArray("fields")
        val rows = (0 until fields.length()).map { fields.getJSONObject(it) }
        return Form(
            doctype = doctype.getString("name"),
            fieldNames = rows.map { it.getString("fieldname") }.toSet(),
            tableByChild =
                rows
                    .filter { it.getString("fieldtype") == "Table" }
                    .associate { it.getString("options") to it.getString("fieldname") },
        )
    }

    private val cases =
        listOf(
            "a/create-error" to "a/schema",
            "a/create-error-constraint" to "a/schema",
            "a/create-error-link" to "a/schema",
            "b/create-error" to "b/schema",
            "b/create-error-child" to "b/schema",
        )

    @Test fun everyRefusedFieldLandsUnderItsFieldOrItsChildTable() {
        cases.forEach { (errorPath, schemaPath) ->
            val form = form("$schemaPath.json")
            val body = read("$errorPath.json")
            val error = decodeError(400, body)
            val failure = SaveFailure.from(error, form.doctype, form.fieldNames, form.tableByChild)

            assertTrue(errorPath, failure.general.isEmpty())
            error.fields.forEach { row ->
                val child = row.doctype != form.doctype
                val message = row.message
                if (child) {
                    val table =
                        checkNotNull(form.tableByChild[row.doctype]) { "$errorPath: no table for ${row.doctype}" }
                    assertEquals(errorPath, message, failure.byTable[table])
                } else {
                    assertEquals(errorPath, message, failure.byField[row.field])
                }
            }
            assertEquals(errorPath, error.fields.count { it.doctype == form.doctype }, failure.byField.size)
        }
    }

    @Test fun rowsNamingNothingOnThisFormStayGeneral() {
        val form = form("a/schema.json")
        val error =
            decodeError(
                400,
                JSONObject(
                    """{"error":{"message":"validation failed","details":{"fields":[
                    {"doctype":"Elsewhere","field":"amount","message":"Not this form."},
                    {"doctype":"Expense","field":"no_such_field","message":"Also not."}]}}}""",
                ),
            )
        val failure = SaveFailure.from(error, form.doctype, form.fieldNames, form.tableByChild)
        assertTrue(failure.byField.isEmpty())
        assertTrue(failure.byTable.isEmpty())
        assertEquals(listOf("Not this form.", "Also not."), failure.general)
    }

    @Test fun aRefusalWithNoRowsSaysItsOwnMessage() {
        val form = form("a/schema.json")
        val error = decodeError(409, read("a/update-conflict.json"))
        val failure = SaveFailure.from(error, form.doctype, form.fieldNames, form.tableByChild)
        assertEquals(listOf("document was modified by another operation"), failure.general)
    }
}
