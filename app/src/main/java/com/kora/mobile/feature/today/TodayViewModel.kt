package com.kora.mobile.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.AttentionLoad
import com.kora.mobile.data.NavigationLoad
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the Engine says about the signed-in person that the page needs: a name and whether tasks exist. */
data class HomeProfile(
    val fullName: String?,
    val supportsRequests: Boolean,
)

/** The three reads the page needs; each fails on its own. */
interface TodaySources {
    suspend fun frame(scope: Scope): NavigationLoad

    suspend fun attention(scope: Scope): AttentionLoad

    /** Null when the Engine cannot be asked and nothing is saved. */
    suspend fun profile(scope: Scope): HomeProfile?
}

/** Holds the [TodayUiState] of one workspace [scope]. Sections load in parallel; one failure leaves the rest. */
class TodayViewModel(
    private val scope: Scope,
    private val sources: TodaySources,
) : ViewModel() {
    private val mutable = MutableStateFlow(TodayUiState())
    val state: StateFlow<TodayUiState> = mutable.asStateFlow()

    private var frameJob: Job? = null
    private var attentionJob: Job? = null

    init {
        refresh()
    }

    /** Reloads every section; what is on screen stays until the new answer arrives. */
    fun refresh() {
        loadFrame()
        loadAttention()
    }

    /** Reloads only "Needs your attention", for its Retry button. */
    fun retryAttention() = loadAttention()

    /** Reloads only the pages and apps sections. */
    fun retryNavigation() = loadFrame()

    private fun loadFrame() {
        frameJob?.cancel()
        frameJob =
            viewModelScope.launch {
                mutable.update { it.copy(quickActions = it.quickActions.orLoading(), apps = it.apps.orLoading()) }
                when (val load = attempt { sources.frame(scope) }) {
                    is NavigationLoad.Loaded ->
                        mutable.update {
                            it.copy(
                                quickActions = TodaySections.quickActions(load.frame),
                                apps = TodaySections.apps(load.frame),
                                showingSavedCopy = load.fromCache,
                            )
                        }
                    else -> mutable.update { it.copy(quickActions = SectionState.Failed, apps = SectionState.Failed) }
                }
            }
    }

    private fun loadAttention() {
        attentionJob?.cancel()
        attentionJob =
            viewModelScope.launch {
                mutable.update { it.copy(attention = it.attention.orLoading()) }
                val profile = attempt { sources.profile(scope) }
                mutable.update { it.copy(welcomeName = profile?.fullName?.trim()?.takeIf(String::isNotEmpty)) }
                if (profile == null || !profile.supportsRequests) {
                    mutable.update { it.copy(attention = SectionState.Hidden) }
                    return@launch
                }
                val section =
                    when (val load = attempt { sources.attention(scope) }) {
                        is AttentionLoad.Loaded ->
                            if (load.items.isEmpty()) SectionState.Empty else SectionState.Items(load.items, load.more)
                        else -> SectionState.Failed
                    }
                mutable.update { it.copy(attention = section) }
            }
    }

    private fun <T> SectionState<T>.orLoading(): SectionState<T> =
        if (this == SectionState.Failed) SectionState.Loading else this

    /** A source that throws is a failed section, not a crashed page. */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun <R> attempt(read: suspend () -> R): R? =
        try {
            read()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
}
