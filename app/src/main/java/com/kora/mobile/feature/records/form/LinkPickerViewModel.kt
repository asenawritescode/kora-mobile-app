package com.kora.mobile.feature.records.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.records.LinkOption
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.domain.model.FieldSchema
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the picker's list is doing. [Idle] is before the picker was first opened. */
enum class LinkStatus { Idle, Loading, Ready, Offline, Failed }

data class LinkPickerState(
    val query: String = "",
    val options: List<LinkOption> = emptyList(),
    val status: LinkStatus = LinkStatus.Idle,
)

/**
 * Searches the records one Link or User field can point at. The first page loads when the picker opens; typing
 * searches from [MIN_LETTERS] letters after a short pause; an answer that arrives after a newer search started is
 * dropped. Shorter text shows the first page again.
 */
class LinkPickerViewModel(
    private val field: FieldSchema,
    private val source: LinkSource,
    private val debounceMillis: Long = DEBOUNCE_MILLIS,
) : ViewModel() {
    private val mutable = MutableStateFlow(LinkPickerState())
    val state: StateFlow<LinkPickerState> = mutable.asStateFlow()

    private var latest = 0
    private var pending: Job? = null

    /** The picker opened: start from an empty search with the first page. */
    fun onOpen() {
        pending?.cancel()
        mutable.update { it.copy(query = "") }
        pending = viewModelScope.launch { load("") }
    }

    fun onQuery(text: String) {
        mutable.update { it.copy(query = text) }
        pending?.cancel()
        val term = text.trim()
        pending =
            viewModelScope.launch {
                if (term.length >= MIN_LETTERS) delay(debounceMillis)
                load(if (term.length >= MIN_LETTERS) term else "")
            }
    }

    private suspend fun load(term: String) {
        val mine = ++latest
        mutable.update { it.copy(status = LinkStatus.Loading) }
        val result = source.search(field, term)
        if (mine != latest) return
        mutable.update {
            when (result) {
                is RecordResult.Ok -> it.copy(options = result.value, status = LinkStatus.Ready)
                is RecordResult.Offline -> it.copy(options = emptyList(), status = LinkStatus.Offline)
                else -> it.copy(options = emptyList(), status = LinkStatus.Failed)
            }
        }
    }

    companion object {
        const val MIN_LETTERS = 2
        const val DEBOUNCE_MILLIS = 150L
    }
}
