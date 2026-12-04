package com.kora.mobile.feature.records.form

import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.FieldDisplay
import com.kora.mobile.domain.records.FormRules
import com.kora.mobile.domain.records.ListColumns
import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.domain.records.Shown
import java.util.Locale

/** One labelled value on a row card. */
data class RowCell(
    val label: String,
    val shown: Shown,
)

/** What a row card says: the title and up to [ListColumns.MAX_COLUMNS] values. */
data class RowSummary(
    val title: Shown,
    val cells: List<RowCell>,
)

/** Turns a child row into card text through [ListColumns] and [FieldDisplay], by `fieldtype` only. */
object ChildRowSummary {
    /**
     * The title field plus the child type's `in_list_view` fields. When the child type marks none, the first
     * visible, editable fields stand in, so a row is never only its title.
     */
    fun of(
        row: ChildRow,
        childType: RecordType,
        currency: Currency,
        locale: Locale,
    ): RowSummary {
        val picked = ListColumns.pick(childType.titleField, childType.fields)
        val titleField = childType.fields.firstOrNull { it.fieldname == picked.title }
        val columns = picked.columns.ifEmpty { standIns(childType.fields, picked.title) }

        fun show(field: FieldSchema) = FieldDisplay.display(field, row[field.fieldname], currency, locale)
        return RowSummary(
            title = titleField?.let(::show) ?: Shown.Empty,
            cells =
                columns
                    .map { RowCell(it.label, show(it)) }
                    .filter { it.shown != Shown.Empty },
        )
    }

    private val excluded = setOf("Table", "Attach Image")

    private fun standIns(
        fields: List<FieldSchema>,
        title: String,
    ): List<FieldSchema> =
        fields
            .filter { !FormRules.isLayout(it) && !it.hidden && it.fieldname != title && it.fieldtype !in excluded }
            .take(ListColumns.MAX_COLUMNS)
}
