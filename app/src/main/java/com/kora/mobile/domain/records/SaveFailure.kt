package com.kora.mobile.domain.records

import com.kora.mobile.domain.model.KoraError

/**
 * What a refused save tells the form: messages under the field they name, under the child table they name, and the
 * rest. The user sees plain sentences, never a code or the raw envelope.
 */
data class SaveFailure(
    val byField: Map<String, String>,
    val byTable: Map<String, String>,
    val general: List<String>,
) {
    companion object {
        private const val TABLE_TYPE = "Table"

        /**
         * Sorts the Engine's field rows for the form of [type]: its own fields, and the Table fields that hold child
         * rows of another type. A row that names neither lands in [general].
         */
        fun from(
            error: KoraError,
            type: RecordType,
        ): SaveFailure {
            val doctype = type.name
            val fieldNames = type.fields.map { it.fieldname }.toSet()
            val tableByChild =
                type.fields
                    .filter { it.fieldtype == TABLE_TYPE && !it.options.isNullOrBlank() }
                    .associate { checkNotNull(it.options) to it.fieldname }
            val fields = linkedMapOf<String, MutableList<String>>()
            val tables = linkedMapOf<String, MutableList<String>>()
            val general = mutableListOf<String>()
            for (row in error.fields) {
                val message = row.message.trim()
                if (message.isEmpty()) continue
                val field = row.field
                val table = row.doctype?.let(tableByChild::get)
                when {
                    field != null && field in fieldNames && (row.doctype == null || row.doctype == doctype) ->
                        fields.getOrPut(field) { mutableListOf() }.add(message)
                    table != null -> tables.getOrPut(table) { mutableListOf() }.add(message)
                    else -> general += message
                }
            }
            if (error.fields.isEmpty() && error.message.isNotBlank()) general += error.message
            return SaveFailure(fields.joinMessages(), tables.joinMessages(), general)
        }
    }
}

private fun Map<String, List<String>>.joinMessages(): Map<String, String> =
    mapValues { (_, messages) -> messages.distinct().joinToString(" ") }
