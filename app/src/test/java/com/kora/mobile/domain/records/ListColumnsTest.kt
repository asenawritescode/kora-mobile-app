package com.kora.mobile.domain.records

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Columns come from the real Engine schemas in `resources/records/`: two types of different shape. */
@RunWith(Parameterized::class)
class ListColumnsFixtureTest(
    private val name: String,
    private val schemaPath: String,
    private val expectedTitle: String,
    private val expectedColumns: List<String>,
) {
    @Test
    fun picksTitleAndColumnsFromTheSchema() {
        val text = checkNotNull(javaClass.getResource("/records/$schemaPath")).readText()
        val root = Json.parseToJsonElement(text).jsonObject
        val data = root.getValue("data").jsonObject
        val doctype = data.getValue("doctype").jsonObject
        val fields =
            doctype.getValue("fields").jsonArray.map { element ->
                val field = element.jsonObject
                ListField(
                    fieldname = field.getValue("fieldname").jsonPrimitive.content,
                    fieldtype = field.getValue("fieldtype").jsonPrimitive.content,
                    label = field.getValue("label").jsonPrimitive.content,
                    inListView = field.getValue("in_list_view").jsonPrimitive.content == "true",
                )
            }
        val picked = ListColumns.pick(doctype.getValue("title_field").jsonPrimitive.content, fields)
        assertEquals(name, expectedTitle, picked.title)
        assertEquals(name, expectedColumns, picked.columns.map { it.fieldname })
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any?>> =
            listOf(
                arrayOf("flat expense type", "a/schema.json", "reference", listOf("expense_date", "payee", "category")),
                arrayOf(
                    "product type with a table and image",
                    "b/schema.json",
                    "product_name",
                    listOf("reference", "category", "selling_price"),
                ),
            )
    }
}

class ListColumnsRuleTest {
    private val amount = ListField("amount", "Currency", "Amount", inListView = true)

    @Test
    fun titleFallsBackToNameWhenTypeHasNone() {
        assertEquals("name", ListColumns.pick("", emptyList()).title)
    }

    @Test
    fun excludesLayoutTablesAndImagesAndCapsAtThree() {
        val fields =
            listOf(
                ListField("title", "Data", "Title", inListView = true),
                ListField("section", "Section Break", "Section", inListView = true),
                ListField("photo", "Attach Image", "Photo", inListView = true),
                ListField("rows", "Table", "Rows", inListView = true),
                amount,
                ListField("a", "Data", "A", inListView = true),
                ListField("b", "Select", "B", inListView = true),
                ListField("c", "Float", "C", inListView = true),
                ListField("hidden", "Data", "Hidden", inListView = false),
            )
        assertEquals(listOf("amount", "a", "b"), ListColumns.pick("title", fields).columns.map { it.fieldname })
    }

    @Test
    fun titleIsNeverRepeatedAsAColumn() {
        val fields = listOf(ListField("reference", "Data", "Reference", inListView = true), amount)
        assertEquals(listOf("amount"), ListColumns.pick("reference", fields).columns.map { it.fieldname })
    }
}
