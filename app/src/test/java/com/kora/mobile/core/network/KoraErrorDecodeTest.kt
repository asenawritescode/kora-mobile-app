package com.kora.mobile.core.network

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class KoraErrorDecodeTest {
    private data class Case(
        val name: String,
        val status: Int,
        val body: String,
        val code: String,
        val message: String,
        val fieldCount: Int,
        val retryable: Boolean = false,
    )

    private val cases =
        listOf(
            Case(
                name = "plain string (401)",
                status = 401,
                body = """{"error":"authentication required"}""",
                code = "http_401",
                message = "authentication required",
                fieldCount = 0,
            ),
            Case(
                name = "message only (404)",
                status = 404,
                body = """{"error":{"message":"Document not found"}}""",
                code = "http_404",
                message = "Document not found",
                fieldCount = 0,
            ),
            Case(
                name = "code and details.fields (400)",
                status = 400,
                body = """{"error":{"code":"kernel.VALIDATION_FAILED",
                    "message":"validation failed","details":{"fields":[
                    {"doctype":"Expense","field":"amount","message":"Amount is required.","type":"ValidationError"},
                    {"doctype":"Product Price","field":"price",
                    "message":"Price is required.","type":"NotNullConstraint"}]}}}""",
                code = "kernel.VALIDATION_FAILED",
                message = "validation failed",
                fieldCount = 2,
            ),
            Case(
                name = "errors array (400)",
                status = 400,
                body = """{"error":{"errors":[{"code":"kernel.VALIDATION_FAILED","message":"validation failed",
                    "details":{"fields":[
                    {"doctype":"Expense","field":"payee","message":"Paid to is required."}]}}]}}""",
                code = "kernel.VALIDATION_FAILED",
                message = "validation failed",
                fieldCount = 1,
            ),
            Case(
                name = "conflict with no fields (409)",
                status = 409,
                body = """{"error":{"code":"kernel.CONFLICT",
                    "message":"document was modified by another operation"}}""",
                code = "kernel.CONFLICT",
                message = "document was modified by another operation",
                fieldCount = 0,
            ),
            Case(
                name = "server error is retryable (500)",
                status = 500,
                body = """{"error":{"message":"boom"}}""",
                code = "http_500",
                message = "boom",
                fieldCount = 0,
                retryable = true,
            ),
            Case(
                name = "no error body",
                status = 502,
                body = """{}""",
                code = "http_502",
                message = "Request failed (502)",
                fieldCount = 0,
                retryable = true,
            ),
            Case(
                name = "old product message is no longer rewritten",
                status = 400,
                body = """{"error":{"message":"Duplicate entry for uq_tabProduct_reference"}}""",
                code = "http_400",
                message = "Duplicate entry for uq_tabProduct_reference",
                fieldCount = 0,
            ),
        )

    @Test fun envelopeFormsDecodeToCodeMessageAndFieldRows() {
        cases.forEach { case ->
            val error = decodeError(case.status, JSONObject(case.body))
            assertEquals(case.name, case.code, error.code)
            assertEquals(case.name, case.message, error.message)
            assertEquals(case.name, case.status, error.status)
            assertEquals(case.name, case.fieldCount, error.fields.size)
            assertEquals(case.name, case.retryable, error.retryable)
        }
    }

    @Test fun fieldRowsKeepDoctypeFieldMessageAndType() {
        val error = decodeError(400, JSONObject(cases[2].body))
        val first = error.fields.first()
        assertEquals("Expense", first.doctype)
        assertEquals("amount", first.field)
        assertEquals("Amount is required.", first.message)
        assertEquals("ValidationError", first.type)
        assertEquals("Product Price", error.fields.last().doctype)
        assertTrue(error.fields.all { it.message.isNotBlank() })
    }
}
