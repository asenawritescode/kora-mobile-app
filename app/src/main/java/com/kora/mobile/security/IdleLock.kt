package com.kora.mobile.security

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How long the app may sit unused before the lock cover appears (DS-Native: "open after 5 min away"). */
const val IDLE_LOCK_MILLIS: Long = 5L * 60L * 1000L

/**
 * Covers the app after [timeoutMillis] without use. It never polls and runs no timer: the caller tells it about
 * activity and about the app going to the background and coming back, and it compares clock readings.
 * [now] must be a monotonic clock in milliseconds. [canLock] says whether this phone has a screen lock to unlock
 * with; when it does not, the app is never covered and never blocked.
 *
 * Only the cover is state here: the page, the sale in progress and the session are not touched by locking.
 */
class IdleLock(
    private val now: () -> Long,
    private val canLock: () -> Boolean,
    private val timeoutMillis: Long = IDLE_LOCK_MILLIS,
) : ViewModel() {
    private val mutableLocked = MutableStateFlow(false)
    private var lastUse = now()

    /** True while the lock cover is shown. */
    val locked: StateFlow<Boolean> = mutableLocked.asStateFlow()

    /** The person touched the app: the idle time starts again. */
    fun onActivity() {
        if (!mutableLocked.value) lastUse = now()
    }

    /** The app left the screen. Time away is counted from here. */
    fun onBackground() {
        if (!mutableLocked.value) lastUse = now()
    }

    /** The app came back. It is covered if it was unused for the whole timeout and the phone has a lock to use. */
    fun onForeground() {
        if (mutableLocked.value) return
        if (now() - lastUse >= timeoutMillis && canLock()) mutableLocked.value = true
    }

    /** The person proved who they are (or there is nothing to prove with): uncover the app. */
    fun unlock() {
        mutableLocked.value = false
        lastUse = now()
    }
}
