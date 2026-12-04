package com.kora.mobile.domain.records

/**
 * One field as a record list sees it: its name, the Engine's `fieldtype`, its label and whether the Engine lists
 * it.
 */
data class ListField(
    val fieldname: String,
    val fieldtype: String,
    val label: String,
    val inListView: Boolean,
)

/**
 * The columns of a record list: the title field (its `fieldname`) and up to [MAX_COLUMNS] fields the Engine marks
 * `in_list_view`, in the order the type declares them. Layout fields, tables and images are never columns.
 */
data class ListColumns(
    val title: String,
    val columns: List<ListField>,
) {
    companion object {
        const val MAX_COLUMNS = 3
        private const val FALLBACK_TITLE = "name"
        private val excludedTypes =
            setOf("Section Break", "Column Break", "Heading", "Tab Break", "Table", "Attach Image")

        /** [titleField] falls back to `name` when the type names none. */
        fun pick(
            titleField: String,
            fields: List<ListField>,
        ): ListColumns {
            val title = titleField.ifBlank { FALLBACK_TITLE }
            val columns =
                fields
                    .asSequence()
                    .filter { it.inListView && it.fieldname != title && it.fieldtype !in excludedTypes }
                    .take(MAX_COLUMNS)
                    .toList()
            return ListColumns(title, columns)
        }
    }
}
