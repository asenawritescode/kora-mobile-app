package com.kora.mobile.feature.records.detail

import com.kora.mobile.feature.records.list.RecordFact
import com.kora.mobile.feature.records.list.RecordRow

/** What the record page shows. */
sealed interface RecordBody {
    data object Loading : RecordBody

    data object NotFound : RecordBody

    data object Refused : RecordBody

    data object Offline : RecordBody

    data object Failed : RecordBody

    data object Loaded : RecordBody
}

/** The record a linked value opens: its [type] (the Link field's options) and its [name]. */
data class RecordLink(
    val type: String,
    val name: String,
)

/** The links of one child row: its title, and its facts by their index in [RecordRow.facts]. */
data class RowLinks(
    val title: RecordLink? = null,
    val facts: Map<Int, RecordLink> = emptyMap(),
)

/**
 * One entry of a section: a labelled value ([Fact.link] is set when the value opens a record), or a child table's
 * rows ([Rows.links] holds one entry per row, or none).
 */
sealed interface RecordItem {
    data class Fact(
        val fact: RecordFact,
        val link: RecordLink? = null,
    ) : RecordItem

    data class Rows(
        val label: String,
        val rows: List<RecordRow>,
        val links: List<RowLinks> = emptyList(),
    ) : RecordItem
}

/** A titled group of items; [title] is null for the fields before the first section break. */
data class RecordSection(
    val title: String?,
    val items: List<RecordItem>,
)

/**
 * Everything the record page draws. [typeLabel] is the record type's label (the top bar), [heading] the record's
 * own title. [canEdit] is true only when the person may write, the type is served by the generic API and the
 * record is a draft (`doc_status` 0).
 */
data class RecordUiState(
    val body: RecordBody = RecordBody.Loading,
    val typeLabel: String = "",
    val heading: String = "",
    val sections: List<RecordSection> = emptyList(),
    val canEdit: Boolean = false,
)

/** What each tap on the record page does. */
data class RecordActions(
    val onEdit: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onOpenLink: (RecordLink) -> Unit = {},
)
