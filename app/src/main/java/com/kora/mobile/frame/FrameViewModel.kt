package com.kora.mobile.frame

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.FrameSources
import com.kora.mobile.data.NavigationLoad
import com.kora.mobile.data.NotificationItem
import com.kora.mobile.data.NotificationsRepository
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the frame knows about the workspace: still asking, ready with the navigation, or nothing to show. */
sealed interface FrameLoad {
    data object Loading : FrameLoad

    /** [fromSavedCopy] is true when the Engine could not be reached and the last saved navigation is shown. */
    data class Ready(
        val model: FrameModel,
        val fromSavedCopy: Boolean,
    ) : FrameLoad

    data object Unavailable : FrameLoad

    /** The Engine no longer accepts this session; the frame signs the person out. */
    data object SessionEnded : FrameLoad
}

/** [creatable] holds the page routes the Engine said the person may create records on. */
data class FrameUiState(
    val load: FrameLoad = FrameLoad.Loading,
    val creatable: Set<String> = emptySet(),
)

/** Holds the frame of one signed-in workspace [scope]: its navigation, create permission per page and notifications. */
class FrameViewModel(
    private val scope: Scope,
    private val sources: FrameSources,
    private val notifications: NotificationsRepository,
    private val endSession: suspend () -> Unit,
) : ViewModel() {
    private val mutable = MutableStateFlow(FrameUiState())
    val state: StateFlow<FrameUiState> = mutable.asStateFlow()

    val feed: StateFlow<List<NotificationItem>> =
        notifications.observe(scope).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    private var loading: Job? = null
    private val asked = mutableSetOf<String>()

    /** Loads the navigation when the frame has none yet (first open, or after signing out). */
    fun open() {
        if (mutable.value.load !is FrameLoad.Ready) reload()
    }

    /** Asks the Engine for the navigation again; the page on screen stays until the answer arrives. */
    fun reload() {
        loading?.cancel()
        loading =
            viewModelScope.launch {
                if (mutable.value.load !is FrameLoad.Ready) mutable.update { it.copy(load = FrameLoad.Loading) }
                val load =
                    when (val answer = sources.navigation(scope)) {
                        is NavigationLoad.Loaded -> FrameLoad.Ready(answer.frame, answer.fromCache)
                        NavigationLoad.Unavailable -> FrameLoad.Unavailable
                        NavigationLoad.SessionEnded -> FrameLoad.SessionEnded
                    }
                mutable.update { it.copy(load = load) }
            }
    }

    /** Asks once per page whether the person may create on it; the answer lands in [FrameUiState.creatable]. */
    fun checkCreate(route: String) {
        if (!asked.add(route)) return
        viewModelScope.launch {
            if (sources.canCreate(scope, route)) mutable.update { it.copy(creatable = it.creatable + route) }
        }
    }

    /** Follows the live event stream and stores what arrives; run it only while the app is in the foreground. */
    suspend fun follow() = notifications.follow(scope)

    fun markRead(id: String) {
        viewModelScope.launch { notifications.markRead(scope, id) }
    }

    fun markAllRead() {
        viewModelScope.launch { notifications.markAllRead(scope) }
    }

    /** Signs out: forgets the saved feed, ends the session and returns the frame to its first state. */
    fun signOut(): Job =
        viewModelScope.launch {
            loading?.cancel()
            asked.clear()
            notifications.clear(scope)
            endSession()
            mutable.value = FrameUiState()
        }

    private companion object {
        const val STOP_MS = 5_000L
    }
}
