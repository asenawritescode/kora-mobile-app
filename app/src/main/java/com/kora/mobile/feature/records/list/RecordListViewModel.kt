package com.kora.mobile.feature.records.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.records.RecordPage
import com.kora.mobile.data.records.RecordQuery
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.feature.records.CurrencySupplier
import com.kora.mobile.feature.records.LinkLabels
import com.kora.mobile.feature.records.detail.linkValuesOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Holds the list of one record type for one workspace [scope]: the first page ordered as the type says, search
 * (after [searchDelayMillis]), the next page when the end is reached, and refresh. A newer request cancels an older
 * one, so a late answer never replaces a fresher list.
 */
@Suppress("TooManyFunctions")
class RecordListViewModel(
    private val scope: Scope,
    private val type: String,
    private val repository: RecordRepository,
    private val currency: CurrencySupplier = CurrencySupplier { Currency.PLAIN },
    private val locale: Locale = Locale.getDefault(),
    private val searchDelayMillis: Long = SEARCH_DELAY_MILLIS,
) : ViewModel() {
    private val mutable = MutableStateFlow(RecordListUiState())
    val state: StateFlow<RecordListUiState> = mutable.asStateFlow()

    private var recordType: RecordType? = null

    /** The title of each linked record read so far (null when it has none), so a page never reads one twice. */
    private val linkTitles = mutableMapOf<Pair<String, String>, String?>()
    private var shownCurrency: Currency? = null
    private var lastQuery = RecordQuery()
    private var loadJob: Job? = null
    private var moreJob: Job? = null
    private var searchJob: Job? = null
    private var seenChanges: Int? = null

    init {
        reload(showLoading = true)
    }

    /** Tries again from the start, with a loading state. */
    fun retry() = reload(showLoading = true)

    /** Pull to refresh: reloads the first page and keeps the rows on screen until it arrives. */
    fun refresh() {
        mutable.update { it.copy(refreshing = true) }
        reload(showLoading = false)
    }

    /**
     * Records were saved somewhere in the app ([version] counts the saves). The first call only notes it; a later,
     * different one reloads the list, so a list opened again after a save shows the new record.
     */
    fun onRecordsChanged(version: Int) {
        val seen = seenChanges
        seenChanges = version
        if (seen != null && seen != version) reload(showLoading = false)
    }

    /** The person typed [text]; the list follows once they pause. */
    fun onSearch(text: String) {
        mutable.update { it.copy(search = text) }
        searchJob?.cancel()
        searchJob =
            viewModelScope.launch {
                delay(searchDelayMillis)
                reload(showLoading = false)
            }
    }

    fun clearSearch() {
        searchJob?.cancel()
        mutable.update { it.copy(search = "") }
        reload(showLoading = true)
    }

    /** The list end came into view: asks for the next page when there is one and none is on its way. */
    fun loadMore() {
        val current = mutable.value
        if (current.body != ListBody.Rows || !current.hasMore || current.loadingMore) return
        if (loadJob?.isActive == true) return
        val query = lastQuery.copy(offset = current.rows.size)
        mutable.update { it.copy(loadingMore = true, loadMoreFailed = false) }
        moreJob =
            viewModelScope.launch {
                when (val result = repository.list(scope, type, query)) {
                    is RecordResult.Ok -> {
                        lastQuery = query
                        val more = rows(result.value)
                        mutable.update {
                            it.copy(
                                rows = (it.rows + more).distinctBy(RecordRow::name),
                                total = result.value.total ?: it.total,
                                hasMore = result.value.hasMore,
                                loadingMore = false,
                            )
                        }
                    }
                    else -> mutable.update { it.copy(loadingMore = false, loadMoreFailed = true) }
                }
            }
    }

    private fun reload(showLoading: Boolean) {
        loadJob?.cancel()
        moreJob?.cancel()
        if (showLoading) {
            mutable.update { it.copy(body = ListBody.Loading, refreshFailed = false, loadingMore = false) }
        }
        loadJob =
            viewModelScope.launch {
                val schema = schema() ?: return@launch
                val search = mutable.value.search
                val query = RecordQuery(search = search, orderBy = RecordRows.orderBy(schema))
                when (val result = repository.list(scope, type, query)) {
                    is RecordResult.Ok -> show(query, search, result.value, rows(result.value))
                    else -> fail(result)
                }
            }
    }

    /** The record type, read once; on failure the page shows why and null comes back. */
    private suspend fun schema(): RecordType? {
        recordType?.let { return it }
        return when (val result = repository.schema(scope, type)) {
            is RecordResult.Ok -> {
                val found = result.value
                recordType = found
                mutable.update { it.copy(label = found.label, canCreate = RecordRows.canCreate(found)) }
                found
            }
            else -> {
                fail(result)
                null
            }
        }
    }

    private suspend fun rows(page: RecordPage): List<RecordRow> {
        val shownIn = shownCurrency ?: currency.currency().also { shownCurrency = it }
        val schema = checkNotNull(recordType)
        val fields = RecordRows(schema, shownIn, locale).shownFields()
        val wanted = page.rows.flatMap { linkValuesOf(it, fields) }.toSet() - linkTitles.keys
        if (wanted.isNotEmpty()) {
            LinkLabels(scope, repository).readAll(wanted).forEach { (key, read) -> linkTitles[key] = read.label }
        }
        val labels = linkTitles.mapNotNull { (key, label) -> label?.let { key to it } }.toMap()
        return RecordRows(schema, shownIn, locale, labels).of(page)
    }

    private fun show(
        query: RecordQuery,
        search: String,
        page: RecordPage,
        rows: List<RecordRow>,
    ) {
        lastQuery = query
        val body =
            when {
                rows.isNotEmpty() -> ListBody.Rows
                search.isBlank() -> ListBody.Empty
                else -> ListBody.NoResults
            }
        mutable.update {
            it.copy(
                body = body,
                rows = rows,
                total = page.total,
                hasMore = page.hasMore,
                loadingMore = false,
                loadMoreFailed = false,
                refreshing = false,
                refreshFailed = false,
            )
        }
    }

    private fun fail(result: RecordResult<*>) {
        val kept = mutable.value.rows.isNotEmpty() && mutable.value.body == ListBody.Rows
        mutable.update {
            if (kept && result is RecordResult.Offline) {
                it.copy(refreshing = false, refreshFailed = true)
            } else {
                it.copy(body = bodyFor(result), refreshing = false, refreshFailed = false, rows = emptyList())
            }
        }
    }

    private companion object {
        const val SEARCH_DELAY_MILLIS = 300L
    }
}

private fun bodyFor(result: RecordResult<*>): ListBody =
    when (result) {
        is RecordResult.Offline -> ListBody.Offline
        is RecordResult.Refused -> ListBody.Refused
        else -> ListBody.Failed
    }
