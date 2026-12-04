package com.kora.mobile.feature.records.form

import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.FormRules
import java.time.ZonedDateTime
import java.util.UUID

/** One row of a Table field: its field values by fieldname, plus `name`. A new row's name starts with `local:`. */
typealias ChildRow = Map<String, Any?>

/** A row taken out of a table, with where it was, so Undo can put it back. */
data class RemovedRow(
    val row: ChildRow,
    val index: Int,
)

/** Add, edit, remove and undo for the rows of one Table field. Pure: rows in, rows out, nothing is mutated. */
object ChildRowOps {
    /** Names with this prefix are rows the Engine has not seen; the payload serializer leaves them out. */
    const val LOCAL_PREFIX = "local:"
    const val NAME = "name"

    /** A blank row with the child type's defaults and a fresh `local:` name. */
    fun newRow(
        fields: List<FieldSchema>,
        now: ZonedDateTime,
        newId: () -> String = { UUID.randomUUID().toString() },
    ): ChildRow = FormRules.initialValues(fields, now) + (NAME to LOCAL_PREFIX + newId())

    fun nameOf(row: ChildRow): String = row[NAME]?.toString().orEmpty()

    fun isNew(row: ChildRow): Boolean = nameOf(row).startsWith(LOCAL_PREFIX)

    fun add(
        rows: List<ChildRow>,
        row: ChildRow,
    ): List<ChildRow> = rows + row

    /** Replaces the row with the same name; a row that is not there yet is added at the end. */
    fun edit(
        rows: List<ChildRow>,
        row: ChildRow,
    ): List<ChildRow> {
        val name = nameOf(row)
        return if (rows.any { nameOf(it) == name }) rows.map { if (nameOf(it) == name) row else it } else rows + row
    }

    /** The rows without [name], and what was removed; the same rows and null when [name] is not there. */
    fun remove(
        rows: List<ChildRow>,
        name: String,
    ): Pair<List<ChildRow>, RemovedRow?> {
        val index = rows.indexOfFirst { nameOf(it) == name }
        if (index < 0) return rows to null
        return (rows.take(index) + rows.drop(index + 1)) to RemovedRow(rows[index], index)
    }

    /** Puts a removed row back where it was (at the end when the table is now shorter); never twice. */
    fun restore(
        rows: List<ChildRow>,
        removed: RemovedRow,
    ): List<ChildRow> {
        if (rows.any { nameOf(it) == nameOf(removed.row) }) return rows
        val at = removed.index.coerceIn(0, rows.size)
        return rows.take(at) + removed.row + rows.drop(at)
    }
}
