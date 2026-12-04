package com.kora.mobile.feature.records.list

import com.kora.mobile.domain.records.Shown

/** One fact on a list row: the field's label and what a person reads for its value. */
data class RecordFact(
    val label: String,
    val shown: Shown,
)

/** One row of a record list: the record's [name] (its id), the [title] to read and its facts. */
data class RecordRow(
    val name: String,
    val title: String,
    val facts: List<RecordFact>,
)

/** What the list area shows. */
sealed interface ListBody {
    data object Loading : ListBody

    /** The type has no records at all. */
    data object Empty : ListBody

    /** A search found nothing. */
    data object NoResults : ListBody

    data object Offline : ListBody

    /** The Engine says this person may not read the list. */
    data object Refused : ListBody

    data object Failed : ListBody

    data object Rows : ListBody
}

/**
 * Everything the list page draws. [label] is the record type's own label. [total] is the Engine's count when it
 * sent one. [refreshFailed] means a pull to refresh failed and the rows are the earlier ones.
 */
data class RecordListUiState(
    val label: String = "",
    val body: ListBody = ListBody.Loading,
    val rows: List<RecordRow> = emptyList(),
    val search: String = "",
    val canCreate: Boolean = false,
    val total: Int? = null,
    val hasMore: Boolean = false,
    val loadingMore: Boolean = false,
    val loadMoreFailed: Boolean = false,
    val refreshing: Boolean = false,
    val refreshFailed: Boolean = false,
) {
    /** The count to show: the Engine's total, or the rows when everything is loaded. */
    val count: Int?
        get() = total ?: rows.size.takeIf { body == ListBody.Rows && !hasMore }
}

/** What each tap on the list page does. */
data class RecordListActions(
    val onOpen: (name: String) -> Unit = {},
    val onNew: () -> Unit = {},
    val onSearch: (String) -> Unit = {},
    val onClearSearch: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onBack: () -> Unit = {},
)
