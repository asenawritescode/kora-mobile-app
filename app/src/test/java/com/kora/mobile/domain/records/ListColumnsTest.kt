package com.kora.mobile.domain.records

import com.kora.mobile.domain.model.FieldSchema
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Columns come from the real Engine schemas in `resources/records/`: two types of different shape. */
@RunWith(RobolectricTestRunner::class)
class ListColumnsFixtureTest {
    private val cases =
        listOf(
            Case("flat expense type", "a/schema.json", "reference", listOf("expense_date", "payee", "category")),
            Case(
                "product type with a table and image",
                "b/schema.json",
                "product_name",
                listOf("reference", "category", "selling_price"),
            ),
        )

    private data class Case(
        val name: String,
        val schemaPath: String,
        val expectedTitle: String,
        val expectedColumns: List<String>,
    )

    @Test
    fun picksTitleAndColumnsFromTheSchema() {
        cases.forEach { case ->
            val text = checkNotNull(javaClass.getResource("/records/${case.schemaPath}")).readText()
            val type = RecordTypeDecoder.decode(JSONObject(text))
            val picked = ListColumns.pick(type.titleField, type.fields)
            assertEquals(case.name, case.expectedTitle, picked.title)
            assertEquals(case.name, case.expectedColumns, picked.columns.map { it.fieldname })
        }
    }
}

class ListColumnsRuleTest {
    private val amount = FieldSchema("amount", fieldtype = "Currency", label = "Amount", inListView = true)

    @Test
    fun titleFallsBackToNameWhenTypeHasNone() {
        assertEquals("name", ListColumns.pick("", emptyList()).title)
    }

    @Test
    fun excludesLayoutTablesAndImagesAndCapsAtThree() {
        val fields =
            listOf(
                FieldSchema("title", fieldtype = "Data", label = "Title", inListView = true),
                FieldSchema("section", fieldtype = "Section Break", label = "Section", inListView = true),
                FieldSchema("photo", fieldtype = "Attach Image", label = "Photo", inListView = true),
                FieldSchema("rows", fieldtype = "Table", label = "Rows", inListView = true),
                amount,
                FieldSchema("a", fieldtype = "Data", label = "A", inListView = true),
                FieldSchema("b", fieldtype = "Select", label = "B", inListView = true),
                FieldSchema("c", fieldtype = "Float", label = "C", inListView = true),
                FieldSchema("hidden", fieldtype = "Data", label = "Hidden", inListView = false),
            )
        assertEquals(listOf("amount", "a", "b"), ListColumns.pick("title", fields).columns.map { it.fieldname })
    }

    @Test
    fun titleIsNeverRepeatedAsAColumn() {
        val reference = FieldSchema("reference", fieldtype = "Data", label = "Reference", inListView = true)
        val fields = listOf(reference, amount)
        assertEquals(listOf("amount"), ListColumns.pick("reference", fields).columns.map { it.fieldname })
    }
}
