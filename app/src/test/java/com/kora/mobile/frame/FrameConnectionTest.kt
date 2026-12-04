package com.kora.mobile.frame

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.data.FrameSources
import com.kora.mobile.data.NavigationLoad
import com.kora.mobile.data.NetworkStatus
import com.kora.mobile.data.NotificationsRepository
import com.kora.mobile.data.Outbox
import com.kora.mobile.data.RealtimeFrame
import com.kora.mobile.design.components.ZANA_BACK_ONLINE_MILLIS
import com.kora.mobile.design.components.ZanaConnection
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A phone whose network and saved changes the test moves by hand. */
class FakeLinks(
    startOnline: Boolean = true,
    var stored: Long? = null,
) : NetworkStatus,
    Outbox {
    val network = MutableStateFlow(startOnline)
    val changes = MutableStateFlow(0)
    val syncs = mutableListOf<String>()
    val marks = mutableListOf<Long>()

    override val online: Flow<Boolean> = network

    override fun waiting(scope: Scope): Flow<Int> = changes

    override fun lastSynced(scope: Scope): Long? = stored

    override fun markSynced(
        scope: Scope,
        at: Long,
    ) {
        marks += at
        stored = at
    }

    override fun syncNow(scope: Scope) {
        syncs += scope.key
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FrameConnectionTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var db: KoraDatabase
    private var clock = CLOCK_START

    private val plain =
        object : PayloadCipher {
            override fun encrypt(value: String) = value

            override fun decrypt(encoded: String) = encoded
        }

    @Before fun open() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, KoraDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() {
        db.close()
        Dispatchers.resetMain()
    }

    private class Navigation(
        var answer: NavigationLoad,
    ) : FrameSources {
        var asked = 0

        override suspend fun navigation(scope: Scope): NavigationLoad {
            asked++
            return answer
        }

        override suspend fun createTarget(
            scope: Scope,
            route: String,
        ): String? = null
    }

    private fun live() = NavigationLoad.Loaded(NavigationFixtures.tillShop, fromCache = false)

    private fun frame(
        navigation: Navigation,
        links: FakeLinks,
    ) = FrameViewModel(
        scope = scope,
        sources = navigation,
        notifications = NotificationsRepository(db.localDao, plain, { _, _ -> emptyFlow<RealtimeFrame>() }),
        network = links,
        outbox = links,
        now = { clock },
        endSession = {},
    ).also { it.open() }

    @Test
    fun onlineWithNothingWaitingShowsNoBanner() {
        val vm = frame(Navigation(live()), FakeLinks())
        val connection = vm.state.value.connection
        assertEquals(ConnectionState(), connection.copy(lastSyncedAt = null))
    }

    @Test
    fun losingTheNetworkIsOfflineAndTheSavedCopyIsOfflineToo() {
        val links = FakeLinks()
        val vm = frame(Navigation(live()), links)
        links.network.value = false
        assertEquals(ZanaConnection.Offline, vm.state.value.connection.link)

        val opened = FakeLinks()
        val fromCopy = frame(Navigation(NavigationLoad.Loaded(NavigationFixtures.noTillShop, fromCache = true)), opened)
        assertEquals(ZanaConnection.Offline, fromCopy.state.value.connection.link)
    }

    @Test
    fun waitingChangesAreCountedAndLastSyncedIsTheMomentItWentOffline() {
        val links = FakeLinks()
        val vm = frame(Navigation(live()), links)
        clock = CLOCK_START + 1
        links.network.value = false
        clock = CLOCK_START + 2
        links.changes.value = 3
        val connection = vm.state.value.connection
        assertEquals(3, connection.waiting)
        assertEquals(CLOCK_START + 1, connection.lastSyncedAt)
        assertEquals(CLOCK_START + 1, links.stored)
    }

    @Test
    fun backOnlineSendsWhatWaitsAsksAgainAndSettlesAfterTheConfirmation() {
        val links = FakeLinks()
        val navigation = Navigation(live())
        val vm = frame(navigation, links)
        links.network.value = false
        links.changes.value = 2
        val asked = navigation.asked

        links.network.value = true
        val back = vm.state.value.connection
        assertEquals(ZanaConnection.BackOnline, back.link)
        assertEquals(2, back.waitingOnReturn)
        assertEquals(listOf(scope.key), links.syncs)
        assertEquals(asked + 1, navigation.asked)

        dispatcher.scheduler.advanceTimeBy(ZANA_BACK_ONLINE_MILLIS + 1)
        assertEquals(ZanaConnection.Online, vm.state.value.connection.link)
    }

    @Test
    fun stillUnreachableAfterTheNetworkReturnsStaysOffline() {
        val links = FakeLinks()
        val navigation = Navigation(live())
        val vm = frame(navigation, links)
        links.network.value = false
        navigation.answer = NavigationLoad.Loaded(NavigationFixtures.tillShop, fromCache = true)
        links.network.value = true
        assertEquals(ZanaConnection.Offline, vm.state.value.connection.link)
    }

    @Test
    fun tryNowAsksAgainAndRunsTheSync() {
        val links = FakeLinks()
        val navigation = Navigation(NavigationLoad.Loaded(NavigationFixtures.tillShop, fromCache = true))
        val vm = frame(navigation, links)
        assertEquals(ZanaConnection.Offline, vm.state.value.connection.link)

        navigation.answer = live()
        vm.tryNow()
        assertEquals(listOf(scope.key), links.syncs)
        assertEquals(ZanaConnection.BackOnline, vm.state.value.connection.link)
    }

    @Test
    fun aRefusedSessionIsReportedWhileOfflineStateIsKept() {
        val links = FakeLinks()
        val navigation = Navigation(live())
        val vm = frame(navigation, links)
        navigation.answer = NavigationLoad.SessionEnded
        vm.reload()
        assertEquals(FrameLoad.SessionEnded, vm.state.value.load)
        assertEquals(ZanaConnection.Online, vm.state.value.connection.link)
    }

    private companion object {
        const val CLOCK_START = 1_000L
    }
}
