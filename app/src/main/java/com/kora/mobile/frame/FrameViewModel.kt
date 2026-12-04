package com.kora.mobile.frame

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.FrameSources
import com.kora.mobile.data.NavigationLoad
import com.kora.mobile.data.NetworkStatus
import com.kora.mobile.data.NotificationItem
import com.kora.mobile.data.NotificationsRepository
import com.kora.mobile.data.Outbox
import com.kora.mobile.design.components.ZANA_BACK_ONLINE_MILLIS
import com.kora.mobile.design.components.ZanaConnection
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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

/**
 * How the phone reaches the Engine, as the banner and the till chip show it. [waiting] is how many saved changes
 * are not yet accepted; [waitingOnReturn] is how many were waiting when the connection came back;
 * [lastSyncedAt] is epoch milliseconds, or null if nothing was ever synced.
 */
data class ConnectionState(
    val link: ZanaConnection = ZanaConnection.Online,
    val waiting: Int = 0,
    val waitingOnReturn: Int = 0,
    val lastSyncedAt: Long? = null,
)

/** [creatable] maps a page route to the record type the person may create there (absent: no New button). */
data class FrameUiState(
    val load: FrameLoad = FrameLoad.Loading,
    val creatable: Map<String, String> = emptyMap(),
    val connection: ConnectionState = ConnectionState(),
)

/**
 * Holds the frame of one signed-in workspace [scope]: its navigation, create permission per page, notifications
 * and the connection state ([network] callbacks plus the [outbox] of saved changes) that the banner shows.
 */
class FrameViewModel(
    private val scope: Scope,
    private val sources: FrameSources,
    private val notifications: NotificationsRepository,
    private val network: NetworkStatus,
    private val outbox: Outbox,
    private val now: () -> Long = System::currentTimeMillis,
    private val endSession: suspend () -> Unit,
) : ViewModel() {
    private val mutable =
        MutableStateFlow(FrameUiState(connection = ConnectionState(lastSyncedAt = outbox.lastSynced(scope))))
    val state: StateFlow<FrameUiState> = mutable.asStateFlow()

    val feed: StateFlow<List<NotificationItem>> =
        notifications.observe(scope).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    private var loading: Job? = null
    private var confirming: Job? = null
    private val asked = mutableSetOf<String>()
    private var networkUp = true
    private var waitingNow = 0
    private var wasInSync = false

    init {
        viewModelScope.launch {
            combine(network.online, outbox.waiting(scope)) { up, waiting -> up to waiting }
                .collect { (up, waiting) -> onSignal(up, waiting) }
        }
    }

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
                change { it.copy(load = load) }
            }
    }

    /** The banner's "Try now": asks the Engine for the navigation again and sends what is waiting. */
    fun tryNow() {
        reload()
        outbox.syncNow(scope)
    }

    private fun onSignal(
        up: Boolean,
        waiting: Int,
    ) {
        val returned = up && !networkUp
        networkUp = up
        waitingNow = waiting
        change { it }
        val inSync = mutable.value.connection.link != ZanaConnection.Offline && waiting == 0
        // In sync now, or was in sync until this moment: either way this is the last time it was known to be.
        if (inSync || wasInSync) {
            val at = now()
            outbox.markSynced(scope, at)
            mutable.update { it.copy(connection = it.connection.copy(lastSyncedAt = at)) }
        }
        wasInSync = inSync
        if (returned) {
            reload()
            outbox.syncNow(scope)
        }
    }

    /** Applies [transform] to the state and keeps the connection in step with it. */
    private fun change(transform: (FrameUiState) -> FrameUiState) {
        val before = mutable.value.connection.link
        mutable.update { withConnection(transform(it), networkUp, waitingNow) }
        val after = mutable.value.connection.link
        if (before == after) return
        confirming?.cancel()
        if (after != ZanaConnection.BackOnline) return
        confirming =
            viewModelScope.launch {
                delay(ZANA_BACK_ONLINE_MILLIS)
                mutable.update(::settled)
            }
    }

    /** Asks once per page whether the person may create on it; the answer lands in [FrameUiState.creatable]. */
    fun checkCreate(route: String) {
        if (!asked.add(route)) return
        viewModelScope.launch {
            val type = sources.createTarget(scope, route) ?: return@launch
            mutable.update { it.copy(creatable = it.creatable + (route to type)) }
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
            change { FrameUiState(connection = it.connection) }
        }

    private companion object {
        const val STOP_MS = 5_000L
    }
}

private fun settled(state: FrameUiState): FrameUiState {
    val connection = state.connection
    if (connection.link != ZanaConnection.BackOnline) return state
    return state.copy(connection = connection.copy(link = ZanaConnection.Online))
}

/** Works out the link from the network and the saved-copy flag; offline to reachable becomes "back online". */
private fun withConnection(
    state: FrameUiState,
    networkUp: Boolean,
    waiting: Int,
): FrameUiState {
    val load = state.load
    val reachable = networkUp && !(load is FrameLoad.Ready && load.fromSavedCopy)
    val previous = state.connection
    val link =
        when {
            !reachable -> ZanaConnection.Offline
            previous.link == ZanaConnection.Offline -> ZanaConnection.BackOnline
            else -> previous.link
        }
    val returned = link == ZanaConnection.BackOnline && previous.link == ZanaConnection.Offline
    val onReturn = if (returned) waiting else previous.waitingOnReturn
    return state.copy(connection = previous.copy(link = link, waiting = waiting, waitingOnReturn = onReturn))
}
