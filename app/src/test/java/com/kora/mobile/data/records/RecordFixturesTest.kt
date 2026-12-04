package com.kora.mobile.data.records

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Engine answers captured in `resources/records/` parse and keep the shape the Records tickets rely on. */
class RecordFixturesTest {
    private fun read(path: String): JsonObject {
        val text = checkNotNull(javaClass.getResource("/records/$path")) { "missing records/$path" }.readText()
        return Json.parseToJsonElement(text).jsonObject
    }

    /** Follows object keys from [root]; the last key may name any element. */
    private fun at(
        root: JsonElement,
        vararg keys: String,
    ): JsonElement = keys.fold(root) { node, key -> node.jsonObject.getValue(key) }

    private fun text(element: JsonElement): String = element.jsonPrimitive.content

    private fun fields(schema: String): List<JsonObject> {
        val all = at(read(schema), "data", "doctype", "fields").jsonArray
        return all.map { it.jsonObject }
    }

    private fun fieldTypes(schema: String): Set<String> = fields(schema).map { text(it.getValue("fieldtype")) }.toSet()

    private val allFiles =
        listOf(
            "navigation",
            "empty-list",
            "link-search",
            "link-search-none",
            "link-target-schema",
            "upload",
            "not-found",
            "unauthenticated",
            "page-manifest",
            "page-manifest-not-found",
            "page-manifests",
            "a/schema",
            "a/list",
            "a/list-page-1",
            "a/list-page-2",
            "a/record",
            "a/create-ok",
            "a/create-error",
            "a/create-error-constraint",
            "a/create-error-link",
            "a/update-ok",
            "a/update-conflict",
            "b/schema",
            "b/child-schema",
            "b/list",
            "b/record",
            "b/create-ok",
            "b/create-error",
            "b/create-error-child",
            "b/update-conflict",
        )

    @Test fun everyFixtureParsesAsAJsonObject() {
        allFiles.forEach { assertTrue("$it is empty", read("$it.json").isNotEmpty()) }
    }

    @Test fun theTwoRecordTypesDifferInFieldTypes() {
        val a = fieldTypes("a/schema.json")
        val b = fieldTypes("b/schema.json")
        assertNotEquals(a, b)
        assertTrue(a.containsAll(listOf("Data", "Date", "Select", "Link", "Float", "Currency")))
        assertTrue(b.containsAll(listOf("Table", "Attach Image")))
    }

    @Test fun aSchemaCarriesThePermissionsOfTheSignedInUser() {
        listOf("a/schema.json", "b/schema.json").forEach {
            val permissions = at(read(it), "data", "permissions").jsonObject
            assertTrue(it, permissions.keys.containsAll(listOf("create", "write", "delete")))
        }
    }

    @Test fun aListIsAnArrayOfRecordsWithATotalWhenItHasRows() {
        listOf("a/list.json", "b/list.json").forEach {
            val root = read(it)
            assertTrue(it, root.getValue("data") is JsonArray)
            val total = text(at(root, "meta", "total")).toInt()
            assertTrue(it, total >= root.getValue("data").jsonArray.size)
        }
        val empty = read("empty-list.json")
        assertEquals(0, empty.getValue("data").jsonArray.size)
        assertTrue("an empty list omits the total", "total" !in at(empty, "meta").jsonObject)
    }

    @Test fun aRecordCarriesItsVersionAndChildRowsSitUnderTheTableField() {
        listOf("a", "b").forEach {
            assertTrue(it, text(at(read("$it/record.json"), "data", "_version")).isNotEmpty())
        }
        val table = fields("b/schema.json").first { text(it.getValue("fieldtype")) == "Table" }
        val rows = at(read("b/record.json"), "data", text(table.getValue("fieldname"))).jsonArray
        assertTrue(rows.isNotEmpty())
    }

    @Test fun validationErrorsCarryFieldMessagesInTheEnvelope() {
        listOf(
            "a/create-error",
            "a/create-error-constraint",
            "a/create-error-link",
            "b/create-error",
            "b/create-error-child",
        ).forEach {
            val failures = at(read("$it.json"), "error", "details", "fields").jsonArray
            assertTrue(it, failures.isNotEmpty())
            failures.forEach { failure ->
                assertTrue(it, text(at(failure, "field")).isNotEmpty())
                assertTrue(it, text(at(failure, "message")).isNotEmpty())
            }
        }
    }

    @Test fun aStaleVersionAnswersWithAConflictCode() {
        listOf("a/update-conflict", "b/update-conflict").forEach {
            assertEquals("kernel.CONFLICT", text(at(read("$it.json"), "error", "code")))
        }
    }

    @Test fun anUploadReturnsThePathTheFieldStores() {
        assertTrue(text(at(read("upload.json"), "data", "path")).isNotEmpty())
    }
}
