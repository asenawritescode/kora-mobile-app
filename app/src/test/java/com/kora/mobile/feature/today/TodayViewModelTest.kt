package com.kora.mobile.feature.today

import com.kora.mobile.data.AttentionItem
import com.kora.mobile.data.AttentionLoad
import com.kora.mobile.data.NavigationLoad
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.ModuleSource
import com.kora.mobile.domain.NavigationInput
import com.kora.mobile.domain.NavigationModel
import com.kora.mobile.domain.PageSource
import com.kora.mobile.domain.ScreenSource
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    /** A fake Engine: each read is a result or a thrown error. */
    private class Sources(
        var frame: () -> NavigationLoad = { NavigationLoad.Unavailable },
        var attention: () -> AttentionLoad = { AttentionLoad.Loaded(emptyList(), false, false) },
        var profile: () -> HomeProfile? = { HomeProfile("Amina Otieno", supportsRequests = true) },
    ) : TodaySources {
        var attentionCalls = 0

        override suspend fun frame(scope: Scope) = frame()

        override suspend fun attention(scope: Scope): AttentionLoad {
            attentionCalls++
            return attention()
        }

        override suspend fun profile(scope: Scope) = profile()
    }

    private fun page(
        name: String,
        label: String,
    ) = PageSource(name, name.lowercase(), label)

    private val tillShop: FrameModel =
        NavigationModel.build(
            NavigationInput(
                modules =
                    listOf(
                        ModuleSource("alpha", "Alpha", listOf(page("Thing", "Things"), page("Other", "Others"))),
                        ModuleSource("beta", "Beta", listOf(page("Gadget", "Gadgets"))),
                    ),
                views = listOf(ScreenSource("pos", "Counter", "/counter", "register", "tenant.alpha")),
            ),
        )

    private val noTillShop: FrameModel =
        NavigationModel.build(
            NavigationInput(listOf(ModuleSource("beta", "Beta", listOf(page("Gadget", "Gadgets"))))),
        )

    private val oneTask = AttentionItem("r1", "Approve it", "Please look", "task")

    private fun model(sources: Sources) = TodayViewModel(scope, sources)

    private fun loaded(frame: FrameModel) = { NavigationLoad.Loaded(frame, fromCache = false) }

    @Test fun allLoadedForATillShop() {
        val sources =
            Sources(loaded(tillShop), { AttentionLoad.Loaded(listOf(oneTask), more = true, fromCache = false) })
        val state = model(sources).state.value
        assertEquals("Amina Otieno", state.welcomeName)
        assertEquals(SectionState.Items(listOf(oneTask), more = true), state.attention)
        val quick = (state.quickActions as SectionState.Items).items
        assertEquals(listOf("Counter", "Things", "Others", "Gadgets"), quick.map { it.label })
        assertEquals(listOf(true, false, false, false), quick.map { it.isRegister })
        val apps = (state.apps as SectionState.Items).items
        assertEquals(listOf("Alpha" to 3, "Beta" to 1), apps.map { it.label to it.pageCount })
        assertFalse(state.showingSavedCopy)
        assertFalse(state.isEmptyWorkspace)
    }

    @Test fun noTillShopHasNoRegisterAction() {
        val state = model(Sources(loaded(noTillShop))).state.value
        val quick = (state.quickActions as SectionState.Items).items
        assertEquals(listOf("Gadgets"), quick.map { it.label })
        assertTrue(quick.none { it.isRegister })
        assertEquals(listOf("Beta"), (state.apps as SectionState.Items).items.map { it.label })
    }

    @Test fun noRequestsMeansAllCaughtUp() {
        val state = model(Sources(loaded(tillShop))).state.value
        assertEquals(SectionState.Empty, state.attention)
        assertTrue(state.quickActions is SectionState.Items)
    }

    @Test fun requestsFailWhileTheRestShows() {
        val sources = Sources(loaded(tillShop), { AttentionLoad.Failed(KoraError("network_error", "offline")) })
        val state = model(sources).state.value
        assertEquals(SectionState.Failed, state.attention)
        assertTrue(state.quickActions is SectionState.Items)
        assertTrue(state.apps is SectionState.Items)
        assertEquals("Amina Otieno", state.welcomeName)
    }

    @Test fun aSourceThatThrowsOnlyFailsItsSection() {
        val sources = Sources(loaded(tillShop), { error("boom") })
        val state = model(sources).state.value
        assertEquals(SectionState.Failed, state.attention)
        assertTrue(state.quickActions is SectionState.Items)
    }

    @Test fun retryRecoversAFailedSection() {
        var up = false
        val sources =
            Sources(loaded(tillShop), {
                if (up) AttentionLoad.Loaded(listOf(oneTask), false, false) else AttentionLoad.Failed(null)
            })
        val viewModel = model(sources)
        assertEquals(SectionState.Failed, viewModel.state.value.attention)
        up = true
        viewModel.retryAttention()
        assertEquals(SectionState.Items(listOf(oneTask)), viewModel.state.value.attention)
    }

    @Test fun offlineUsesTheSavedCopy() {
        val sources =
            Sources(
                { NavigationLoad.Loaded(tillShop, fromCache = true) },
                { AttentionLoad.Loaded(listOf(oneTask), false, fromCache = true) },
            )
        val state = model(sources).state.value
        assertTrue(state.showingSavedCopy)
        assertTrue(state.quickActions is SectionState.Items)
        assertEquals(SectionState.Items(listOf(oneTask)), state.attention)
    }

    @Test fun offlineWithNothingSavedFailsThePagesButNotTheName() {
        val state = model(Sources({ NavigationLoad.Unavailable })).state.value
        assertEquals(SectionState.Failed, state.quickActions)
        assertEquals(SectionState.Failed, state.apps)
        assertEquals("Amina Otieno", state.welcomeName)
        assertFalse(state.isEmptyWorkspace)
    }

    @Test fun emptyNavigationOmitsEveryDataSection() {
        val emptyFrame = NavigationModel.build(NavigationInput(emptyList()))
        val sources = Sources(loaded(emptyFrame), profile = { HomeProfile(null, false) })
        val viewModel = model(sources)
        val state = viewModel.state.value
        assertEquals(SectionState.Hidden, state.quickActions)
        assertEquals(SectionState.Hidden, state.apps)
        assertEquals(SectionState.Hidden, state.attention)
        assertEquals(null, state.welcomeName)
        assertTrue(state.isEmptyWorkspace)
        assertEquals(0, sources.attentionCalls)
    }

    @Test fun noRequestsCapabilityHidesAttentionWithoutAskingTheEngine() {
        val sources = Sources(loaded(tillShop), profile = { HomeProfile("  ", supportsRequests = false) })
        val state = model(sources).state.value
        assertEquals(SectionState.Hidden, state.attention)
        assertEquals(null, state.welcomeName)
        assertEquals(0, sources.attentionCalls)
    }

    @Test fun anUnreadableProfileHidesAttention() {
        val state = model(Sources(loaded(tillShop), profile = { null })).state.value
        assertEquals(SectionState.Hidden, state.attention)
        assertTrue(state.quickActions is SectionState.Items)
    }

    @Test fun quickActionsAreCappedAndSettingsAreLeftOut() {
        val pages = (1..9).map { page("Rec$it", "Record $it") } + page("Prefs", "Shop Settings")
        val frame = NavigationModel.build(NavigationInput(listOf(ModuleSource("m", "Mod", pages))))
        val section = TodaySections.quickActions(frame) as SectionState.Items
        assertEquals(TodaySections.MAX_QUICK_ACTIONS, section.items.size)
        assertTrue(section.more)
        assertTrue(section.items.none { it.label.contains("Settings") })
    }
}
