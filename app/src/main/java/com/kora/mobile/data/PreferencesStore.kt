package com.kora.mobile.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kora.mobile.design.theme.ZanaThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Preferences that belong to this phone, not to the account: they stay on the device across restarts. */
interface DevicePreferences {
    /** The chosen theme; [ZanaThemeMode.System] until the person picks one. */
    val themeMode: Flow<ZanaThemeMode>

    suspend fun setThemeMode(mode: ZanaThemeMode)
}

/** [DevicePreferences] kept in a DataStore file. */
class PreferencesStore(
    private val dataStore: DataStore<Preferences>,
) : DevicePreferences {
    override val themeMode: Flow<ZanaThemeMode> =
        dataStore.data.map { ZanaThemeMode.parse(it[ThemeKey]) }

    override suspend fun setThemeMode(mode: ZanaThemeMode) {
        dataStore.edit { it[ThemeKey] = mode.name.lowercase() }
    }

    companion object {
        private const val STORE_NAME = "zana_preferences"
        private const val LEGACY_FILE = "kora_preferences"
        private const val THEME_KEY = "theme_mode"
        private val ThemeKey = stringPreferencesKey(THEME_KEY)

        private val Context.store: DataStore<Preferences> by preferencesDataStore(
            name = STORE_NAME,
            produceMigrations = { context ->
                // Carries over a theme chosen before this store existed.
                listOf(SharedPreferencesMigration(context, LEGACY_FILE, setOf(THEME_KEY)))
            },
        )

        /** The store of the app, one per process. */
        fun of(context: Context): PreferencesStore = PreferencesStore(context.applicationContext.store)
    }
}
