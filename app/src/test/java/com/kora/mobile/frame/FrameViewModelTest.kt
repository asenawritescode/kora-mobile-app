package com.kora.mobile.frame

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.data.FrameSources
import com.kora.mobile.data.NavigationLoad
import com.kora.mobile.data.NotificationsRepository
import com.kora.mobile.data.RealtimeFrame
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FrameViewModelTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private lateinit var db: KoraDatabase

    private val plain =
        object : PayloadCipher {
            override fun encrypt(value: String) = value

            override fun decrypt(encoded: String) = encoded
        }

    @Before fun open() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db =
            Room
                .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), KoraDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }

    @After fun close() {
        db.close()
        Dispatchers.resetMain()
    }

    private class Sources(
        var navigation: () -> NavigationLoad,
        val creatable: Map<String, String> = emptyMap(),
    ) : FrameSources {
        val asked = mutableListOf<String>()

        override suspend fun navigation(scope: Scope) = navigation()

        override suspend fun createTarget(
            scope: Scope,
            route: String,
        ): String? {
            asked += route
            return creatable[route]
        }
    }

    private fun viewModel(
        sources: Sources,
        ended: () -> Unit = {},
    ) = FrameViewModel(
        scope,
        sources,
        NotificationsRepository(db.localDao, plain, { _, _ -> emptyFlow<RealtimeFrame>() }),
        FakeLinks(),
        FakeLinks(),
        endSession = { ended() },
    )

    @Test
    fun opensWithTheNavigationOfEachShop() {
        val cases =
            listOf(
                "till shop" to NavigationFixtures.tillShop,
                "no-till shop" to NavigationFixtures.noTillShop,
            )
        for ((name, model) in cases) {
            val vm = viewModel(Sources({ NavigationLoad.Loaded(model, fromCache = false) }))
            assertEquals(name, FrameLoad.Loading, vm.state.value.load)
            vm.open()
            assertEquals(name, FrameLoad.Ready(model, fromSavedCopy = false), vm.state.value.load)
        }
    }

    @Test
    fun savedCopyIsFlaggedAndRetryRecoversFromNothingToShow() {
        var answer: NavigationLoad = NavigationLoad.Unavailable
        val vm = viewModel(Sources({ answer }))
        vm.open()
        assertEquals(FrameLoad.Unavailable, vm.state.value.load)

        answer = NavigationLoad.Loaded(NavigationFixtures.noTillShop, fromCache = true)
        vm.reload()
        assertEquals(FrameLoad.Ready(NavigationFixtures.noTillShop, fromSavedCopy = true), vm.state.value.load)
    }

    @Test
    fun aRefusedSessionIsReportedSoTheFrameCanSignOut() {
        val vm = viewModel(Sources({ NavigationLoad.SessionEnded }))
        vm.open()
        assertEquals(FrameLoad.SessionEnded, vm.state.value.load)
    }

    @Test
    fun theNewButtonRoutesAreOnlyThoseTheEngineAllowsAndEachIsAskedOnce() {
        val sources = Sources({ NavigationLoad.Unavailable }, creatable = mapOf("/workspace/item" to "item"))
        val vm = viewModel(sources)
        for (route in listOf("/workspace/item", "/workspace/other", "/workspace/item")) {
            vm.checkCreate(route)
        }
        assertEquals(mapOf("/workspace/item" to "item"), vm.state.value.creatable)
        assertEquals(listOf("/workspace/item", "/workspace/other"), sources.asked)
    }

    @Test
    fun signOutEndsTheSessionAndStartsTheFrameOver() {
        var ended = 0
        val vm = viewModel(Sources({ NavigationLoad.Loaded(NavigationFixtures.tillShop, false) }), { ended++ })
        vm.open()
        runBlocking { vm.signOut().join() }
        assertEquals(1, ended)
        val reset = vm.state.value
        assertEquals(FrameLoad.Loading, reset.load)
        assertTrue(reset.creatable.isEmpty())
        vm.open()
        val expected = FrameLoad.Ready(NavigationFixtures.tillShop, false)
        assertEquals(expected, vm.state.value.load)
    }
}
