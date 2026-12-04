package com.kora.mobile.feature.records.detail

import com.kora.mobile.data.records.valueOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.FieldDisplay
import com.kora.mobile.domain.records.FormRules
import com.kora.mobile.domain.records.ListColumns
import com.kora.mobile.domain.records.RecordAccess
import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.domain.records.Shown
import com.kora.mobile.feature.records.list.RecordFact
import com.kora.mobile.feature.records.list.RecordRow
import org.json.JSONObject
import java.util.Locale

/** The rows of a child table stored under [field] in a record answer. */
internal fun childRowsOf(
    row: JSONObject,
    field: String,
): List<JSONObject> {
    val array = row.optJSONArray(field) ?: return emptyList()
    return (0 until array.length()).mapNotNull(array::optJSONObject)
}

/** The distinct (target, value) pairs of the Link fields in [fields] that [row] holds. */
internal fun linkValuesOf(
    row: JSONObject,
    fields: List<FieldSchema>,
): Set<Pair<String, String>> =
    fields
        .filter { it.fieldtype == LINK && !it.options.isNullOrBlank() }
        .mapNotNull { field ->
            val value = row.valueOrNull(field.fieldname)?.toString()?.takeIf(String::isNotBlank)
            value?.let { field.options.orEmpty() to it }
        }.toSet()

internal const val TABLE = "Table"
internal const val LINK = "Link"
private const val NAME = "name"
private const val DOC_STATUS = "doc_status"
private val SECTION_TYPES = setOf("Section Break", "Heading")
private val NOT_COLUMNS = setOf("Table", "Attach Image")

/**
 * What reading the linked records found: [labels] holds the label of each (target, value) pair, and [refused] the
 * pairs the person may not read. A refused pair is shown but does not open.
 */
internal data class LinkLookup(
    val labels: Map<Pair<String, String>, String> = emptyMap(),
    val refused: Set<Pair<String, String>> = emptySet(),
)

/**
 * Turns one record answer into the page's state. It dispatches on `fieldtype` and the schema's own flags only.
 * [lookup] holds the label found for each linked (target, value) pair; a pair without one reads as its stored name.
 */
internal class RecordPageBuilder(
    private val currency: Currency,
    private val locale: Locale,
    private val lookup: LinkLookup,
) {
    fun build(
        schema: RecordType,
        row: JSONObject,
        children: Map<String, RecordType>,
    ): RecordUiState {
        val editable = schema.permissions.write && schema.access is RecordAccess.Generic && row.optInt(DOC_STATUS) == 0
        return RecordUiState(
            body = RecordBody.Loaded,
            typeLabel = schema.label,
            heading = headingOf(schema, row),
            sections = sections(schema, row, children),
            canEdit = editable,
        )
    }

    private fun sections(
        schema: RecordType,
        row: JSONObject,
        children: Map<String, RecordType>,
    ): List<RecordSection> {
        val values = buildMap { row.keys().forEach { key -> put(key, row.valueOrNull(key)) } }
        val done = mutableListOf<RecordSection>()
        var title: String? = null
        var items = mutableListOf<RecordItem>()
        for (field in schema.fields) {
            when {
                field.fieldtype in SECTION_TYPES -> {
                    if (items.isNotEmpty()) done += RecordSection(title, items)
                    items = mutableListOf()
                    title = field.label.takeIf(String::isNotBlank)
                }
                FormRules.isLayout(field) || !FormRules.visible(field, values) -> Unit
                field.fieldtype == TABLE -> {
                    val (rows, links) = childRows(childRowsOf(row, field.fieldname), children[field.options])
                    items += RecordItem.Rows(field.label, rows, links)
                }
                else -> {
                    val shown = read(field, row.valueOrNull(field.fieldname))
                    if (shown != Shown.Empty) {
                        items += RecordItem.Fact(RecordFact(field.label, shown), linkOf(field, row))
                    }
                }
            }
        }
        if (items.isNotEmpty()) done += RecordSection(title, items)
        return done
    }

    /**
     * A child row reads as a title and up to three facts. The columns are the child type's list columns; a child
     * type that marks none uses its first visible fields. With no title field the first column is the title.
     */
    private fun childRows(
        rows: List<JSONObject>,
        child: RecordType?,
    ): Pair<List<RecordRow>, List<RowLinks>> {
        val fields = child?.fields.orEmpty()
        val picked = ListColumns.pick(child?.titleField.orEmpty(), fields)
        val titled = child?.titleField?.isNotBlank() == true
        val columns = picked.columns.ifEmpty { firstVisible(fields, picked.title.takeIf { titled }) }
        val titleField = if (titled) fields.firstOrNull { it.fieldname == picked.title } else columns.firstOrNull()
        val skipped = if (titled) 0 else 1
        val built =
            rows.map { row ->
                val cells = columns.map { RecordFact(it.label, read(it, row.valueOrNull(it.fieldname))) }
                val first = (cells.firstOrNull()?.shown as? Shown.Text)?.text
                val title = if (titled) textOf(row, picked.title, fields) else first
                val facts = if (titled) cells else cells.drop(1)
                val links =
                    RowLinks(
                        title = titleField?.let { linkOf(it, row) },
                        facts =
                            columns
                                .drop(skipped)
                                .mapIndexedNotNull { index, field -> linkOf(field, row)?.let { index to it } }
                                .toMap(),
                    )
                RecordRow(row.optString(NAME), title ?: row.optString(NAME), facts) to links
            }
        return built.map { it.first } to built.map { it.second }
    }

    /**
     * The record a Link field's value opens, from the field's own type and options only. Null for an empty value, a
     * field that is not a Link (a User field has no page) and a record the person may not read.
     */
    private fun linkOf(
        field: FieldSchema,
        row: JSONObject,
    ): RecordLink? {
        val target = field.options?.takeIf(String::isNotBlank)
        val value = row.valueOrNull(field.fieldname)?.toString()?.takeIf(String::isNotBlank)
        if (field.fieldtype != LINK || target == null || value == null) return null
        return RecordLink(target, value).takeIf { (target to value) !in lookup.refused }
    }

    private fun firstVisible(
        fields: List<FieldSchema>,
        title: String?,
    ): List<FieldSchema> =
        fields
            .filter { !FormRules.isLayout(it) && it.fieldtype !in NOT_COLUMNS && !it.hidden && it.fieldname != title }
            .take(ListColumns.MAX_COLUMNS)

    private fun textOf(
        row: JSONObject,
        fieldname: String,
        fields: List<FieldSchema>,
    ): String? {
        val field = fields.firstOrNull { it.fieldname == fieldname } ?: return row.valueOrNull(fieldname)?.toString()
        return (read(field, row.valueOrNull(fieldname)) as? Shown.Text)?.text
    }

    private fun headingOf(
        schema: RecordType,
        row: JSONObject,
    ): String {
        val field = schema.fields.firstOrNull { it.fieldname == schema.titleField }
        val text = field?.let { (read(it, row.valueOrNull(it.fieldname)) as? Shown.Text)?.text }
        return text?.takeIf(String::isNotBlank) ?: row.optString(NAME)
    }

    private fun read(
        field: FieldSchema,
        value: Any?,
    ): Shown {
        val shown = FieldDisplay.display(field, value, currency, locale)
        if (field.fieldtype != LINK || shown !is Shown.Text) return shown
        return lookup.labels[field.options.orEmpty() to shown.text]?.let { Shown.Text(it) } ?: shown
    }
}
