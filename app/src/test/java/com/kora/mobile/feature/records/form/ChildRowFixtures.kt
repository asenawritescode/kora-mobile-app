package com.kora.mobile.feature.records.form

import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.domain.records.RecordTypeDecoder
import org.json.JSONObject

/** The Engine's real answers in `resources/records/`, read as the Records tickets read them. */
internal object ChildRowFixtures {
    private fun text(path: String) =
        checkNotNull(javaClass.getResource("/records/$path")) { "missing $path" }.readText()

    fun type(path: String): RecordType = RecordTypeDecoder.decode(JSONObject(text(path)))

    /** The `prices` rows of the product record: child rows with ULID names and the literal `"<nil>"` `_version`. */
    fun priceRows(): List<ChildRow> = rows("b/record.json", "prices")

    /** A flat record as one row, to summarise a type of different shape (no Table). */
    fun expenseRow(): ChildRow = row(JSONObject(text("a/record.json")).getJSONObject("data"))

    private fun rows(
        path: String,
        table: String,
    ): List<ChildRow> {
        val array = JSONObject(text(path)).getJSONObject("data").getJSONArray(table)
        return (0 until array.length()).map { row(array.getJSONObject(it)) }
    }

    private fun row(json: JSONObject): ChildRow =
        json.keys().asSequence().associateWith { if (json.isNull(it)) null else json.get(it) }
}
