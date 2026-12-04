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
 * The last time the app was in use is kept in [store], so a cold start (after the process was killed, or after a
 * reboot) covers the app when it was away for the timeout or the phone booted since. [bootCount] is this boot's
 * count; it changes on every reboot, and monotonic clock readings only mean something within one boot.
 *
 * Only the cover is state here: the page, the sale in progress and the session are not touched by locking.
 */
class IdleLock(
    private val now: () -> Long,
    private val canLock: () -> Boolean,
    private val timeoutMillis: Long = IDLE_LOCK_MILLIS,
    private val store: LastActiveStore = LastActiveStore.None,
    private val bootCount: Int = 0,
) : ViewModel() {
    private val mutableLocked = MutableStateFlow(false)
    private var lastUse = now()
    private var savedAt = lastUse

    /** True while the lock cover is shown. */
    val locked: StateFlow<Boolean> = mutableLocked.asStateFlow()

    init {
        restoreLastUse()
    }

    /** The person touched the app: the idle time starts again. */
    fun onActivity() {
        if (mutableLocked.value) return
        lastUse = now()
        // Touches come in bursts (every pointer event), so the store is written at most once a second.
        if (lastUse - savedAt >= SAVE_EVERY_MILLIS) save()
    }

    /** The app left the screen. Time away is counted from here. */
    fun onBackground() {
        if (mutableLocked.value) return
        lastUse = now()
        save()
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
        save()
    }

    /**
     * A cold start covers the app when the phone booted since the last use, or when the last use is at least the
     * timeout ago. Nothing saved means a first run: not covered. A covered start keeps the old moment in the store,
     * so killing the app while covered does not clear the cover.
     */
    private fun restoreLastUse() {
        val saved = store.read()
        lastUse = now()
        val away = saved != null && (saved.bootCount != bootCount || lastUse - saved.elapsedMillis >= timeoutMillis)
        if (away && canLock()) {
            mutableLocked.value = true
        } else {
            save()
        }
    }

    private fun save() {
        savedAt = lastUse
        store.write(LastActive(elapsedMillis = lastUse, bootCount = bootCount))
    }

    private companion object {
        const val SAVE_EVERY_MILLIS: Long = 1_000L
    }
}
