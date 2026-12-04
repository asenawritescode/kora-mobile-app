package com.kora.mobile.feature.records.list

import com.kora.mobile.data.records.RecordPage
import com.kora.mobile.data.records.valueOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.records.FieldDisplay
import com.kora.mobile.domain.records.ListColumns
import com.kora.mobile.domain.records.RecordAccess
import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.domain.records.Shown
import org.json.JSONObject
import java.util.Locale

/**
 * Turns a page of Engine rows of [schema] into list rows: the title field and the type's list columns, read through
 * [FieldDisplay]. It dispatches on `fieldtype` only.
 */
internal class RecordRows(
    private val schema: RecordType,
    private val currency: Currency,
    private val locale: Locale,
) {
    fun of(page: RecordPage): List<RecordRow> {
        val columns = ListColumns.pick(schema.titleField, schema.fields)
        val titleField = schema.fields.firstOrNull { it.fieldname == columns.title }
        return page.rows.map { row ->
            val title = titleField?.let { FieldDisplay.display(it, row.valueOrNull(columns.title), currency, locale) }
            RecordRow(
                name = row.optString(NAME),
                title = (title as? Shown.Text)?.text ?: titleOf(row, columns.title),
                facts =
                    columns.columns.map { field ->
                        val value = row.valueOrNull(field.fieldname)
                        RecordFact(field.label, FieldDisplay.display(field, value, currency, locale))
                    },
            )
        }
    }

    private fun titleOf(
        row: JSONObject,
        titleField: String,
    ): String = row.valueOrNull(titleField)?.toString()?.takeIf(String::isNotBlank) ?: row.optString(NAME)

    companion object {
        private const val NAME = "name"

        /** The type's own order, as the Engine's `order_by` reads it; blank when the type names none. */
        fun orderBy(schema: RecordType): String =
            if (schema.sortField.isBlank()) "" else "${schema.sortField} ${schema.sortOrder.lowercase()}".trim()

        /** New is offered only where the generic API writes and the person may create. */
        fun canCreate(schema: RecordType): Boolean = schema.permissions.create && schema.access is RecordAccess.Generic
    }
}
