package com.kora.mobile.security

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings

/** When the app was last in use: a monotonic clock reading and the boot count it was taken in. */
data class LastActive(
    val elapsedMillis: Long,
    val bootCount: Int,
)

/** Keeps the [LastActive] moment across process death, so a cold start can tell how long the app was away. */
interface LastActiveStore {
    fun read(): LastActive?

    fun write(last: LastActive)

    /** Keeps nothing: the lock then starts fresh on every start. */
    object None : LastActiveStore {
        override fun read(): LastActive? = null

        override fun write(last: LastActive) = Unit
    }
}

/** [LastActiveStore] kept in a SharedPreferences file of its own. */
class SharedPreferencesLastActiveStore(
    private val prefs: SharedPreferences,
) : LastActiveStore {
    override fun read(): LastActive? {
        if (!prefs.contains(ELAPSED_KEY) || !prefs.contains(BOOT_KEY)) return null
        return LastActive(elapsedMillis = prefs.getLong(ELAPSED_KEY, 0L), bootCount = prefs.getInt(BOOT_KEY, 0))
    }

    override fun write(last: LastActive) {
        prefs
            .edit()
            .putLong(ELAPSED_KEY, last.elapsedMillis)
            .putInt(BOOT_KEY, last.bootCount)
            .apply()
    }

    private companion object {
        const val ELAPSED_KEY = "elapsed_millis"
        const val BOOT_KEY = "boot_count"
    }
}

/** The store of the idle lock, in its own preferences file. */
fun lastActiveStore(context: Context): LastActiveStore =
    SharedPreferencesLastActiveStore(
        context.getSharedPreferences(PREFERENCES_FILE, Context.MODE_PRIVATE),
    )

/** How many times this phone has booted: it changes on every reboot. */
fun bootCount(context: Context): Int =
    Settings.Global.getInt(
        context.contentResolver,
        Settings.Global.BOOT_COUNT,
        0,
    )

private const val PREFERENCES_FILE = "zana_idle_lock"
