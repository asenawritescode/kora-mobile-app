package com.kora.mobile.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.kora.mobile.design.theme.ZanaThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class PreferencesStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun open(
        file: File,
        job: Job,
    ): PreferencesStore {
        val dataStore: DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                scope = CoroutineScope(UnconfinedTestDispatcher() + job),
                produceFile = { file },
            )
        return PreferencesStore(dataStore)
    }

    @Test
    fun defaultsToSystemWhenNothingWasChosen() =
        runTest {
            val store = open(File(folder.root, "a.preferences_pb"), Job())
            assertEquals(ZanaThemeMode.System, store.themeMode.first())
        }

    @Test
    fun everyThemeChoiceSurvivesARestart() =
        runTest {
            ZanaThemeMode.entries.forEach { mode ->
                val file = File(folder.root, "${mode.name}.preferences_pb")
                val firstRun = Job()
                open(file, firstRun).setThemeMode(mode)
                firstRun.cancel() // the process ends

                val secondRun = Job()
                assertEquals(mode, open(file, secondRun).themeMode.first())
                secondRun.cancel()
            }
        }

    @Test
    fun laterChoiceReplacesEarlierOne() =
        runTest {
            val store = open(File(folder.root, "b.preferences_pb"), Job())
            store.setThemeMode(ZanaThemeMode.Dark)
            store.setThemeMode(ZanaThemeMode.Light)
            assertEquals(ZanaThemeMode.Light, store.themeMode.first())
        }
}
