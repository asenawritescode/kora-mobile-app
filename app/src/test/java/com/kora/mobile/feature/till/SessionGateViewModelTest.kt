package com.kora.mobile.feature.till

import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.data.RowsLoad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SessionGateViewModelTest {
    private val full = TillFixtures.contract()
    private val session = JSONObject().put("name", "SESSION-1")

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun gate(
        source: FakeOpening,
        withoutOps: Array<String> = emptyArray(),
        cashier: String? = "Joseph K.",
    ): SessionGateViewModel {
        val contract = if (withoutOps.isEmpty()) full else TillFixtures.contract(*withoutOps)
        return SessionGateViewModel(source, TillFixtures.setup(contract, cashier), TillFixtures.clock)
    }

    private fun SessionGateViewModel.form() = (state.value as SessionGateState.Opening).form

    @Test fun openSessionShowsTheTill() {
        val vm = gate(FakeOpening(session = RowsLoad.Loaded(listOf(session), false)))
        assertEquals("SESSION-1", (vm.state.value as SessionGateState.Open).session.getString("name"))
    }

    @Test fun noSessionShowsOnlyOpening() {
        val vm = gate(FakeOpening())
        val form = vm.form()
        assertEquals("Counter 1", form.counter?.label)
        assertEquals("Joseph K.", form.cashierName)
        assertEquals("Wed 18 Nov, 07:58", form.clock)
        assertNull(form.lastClose)
        assertTrue(form.canOpen)
    }

    @Test fun lastCloseUsesTheCashierName() {
        val vm = gate(FakeOpening(lastClose = RowsLoad.Loaded(listOf(FakeOpening.close("Mary W.")), false)))
        val close = vm.form().lastClose!!
        assertEquals("Mary W.", close.cashierName)
        assertEquals(ClosedWhen.LastNight("21:04"), close.closedWhen)
        assertEquals("KES 2,000", close.left)
    }

    @Test fun lastCloseWithoutANameNeverShowsTheLoginId() {
        val vm = gate(FakeOpening(lastClose = RowsLoad.Loaded(listOf(FakeOpening.close(null)), false)))
        assertNull(vm.form().lastClose!!.cashierName)
    }

    @Test fun lastCloseAsksForTheCounterOnlyByItsPublishedInputs() {
        val source = FakeOpening(lastClose = RowsLoad.Loaded(listOf(FakeOpening.close("Mary W.")), false))
        gate(source)
        val input = source.lastCloseInputs.single()
        val keys = input.keys().asSequence().toSet()
        assertEquals(setOf("register"), keys)
        assertEquals("REG-1", input.getString("register"))
    }

    @Test fun openingSendsTheTypedAmountWithTheCounterInputs() {
        val source = FakeOpening(sessionAfterSync = session)
        val vm = gate(source)
        vm.onAmount("2000")
        vm.onOpen()
        val body = source.sent.single().first
        assertEquals(2000, body.getInt("opening_float"))
        assertEquals("REG-1", body.getString("register"))
        assertEquals("LOC-1", body.getString("location"))
        val open = vm.state.value as SessionGateState.Open
        assertEquals("KES 2,000", open.openedFloat)
    }

    @Test fun aRetryOfTheSameInputKeepsItsKeyAndAChangedInputGetsANewOne() {
        val source = FakeOpening()
        val vm = gate(source)
        vm.onAmount("2000")
        vm.onOpen()
        assertEquals(OpenTillProblem.Waiting, vm.form().problem)
        vm.onOpen()
        vm.onAmount("2500")
        vm.onOpen()
        val keys = source.sent.map { it.second }
        assertEquals(keys[0], keys[1])
        assertNotEquals(keys[0], keys[2])
    }

    @Test fun aRejectedOpenShowsAProblemAndFreesTheButton() {
        val vm = gate(FakeOpening(sendResult = { ExecuteResult.NotPublished }))
        vm.onAmount("100")
        vm.onOpen()
        assertEquals(OpenTillProblem.CannotOpen, vm.form().problem)
        assertFalse(vm.form().busy)
    }

    @Test fun noConnectionShowsWaitingAndKeepsTheKeyForTheRetry() {
        val source = FakeOpening(sendResult = { ExecuteResult.NeedsConnection })
        val vm = gate(source)
        vm.onAmount("100")
        vm.onOpen()
        assertEquals(OpenTillProblem.Waiting, vm.form().problem)
        assertFalse(vm.form().busy)
        vm.onOpen()
        assertEquals(source.sent[0].second, source.sent[1].second)
    }

    @Test fun severalCountersWaitForAPick() {
        val source =
            FakeOpening(
                counters =
                    RowsLoad.Loaded(
                        listOf(FakeOpening.counter("REG-1", "Counter 1"), FakeOpening.counter("REG-2", "Back door")),
                        false,
                    ),
                lastClose = RowsLoad.Loaded(listOf(FakeOpening.close("Mary W.")), false),
            )
        val vm = gate(source)
        assertFalse(vm.form().canOpen)
        vm.onOpen()
        assertTrue(source.sent.isEmpty())
        vm.onCounter("REG-2")
        assertTrue(vm.form().canOpen)
        assertEquals("REG-2", source.lastCloseInputs.last().getString("register"))
    }

    @Test fun readFailuresAndMissingPartsAreProblemsNotCrashes() {
        assertEquals(
            SessionGateState.Problem(GateProblem.CannotCheck),
            gate(FakeOpening(session = RowsLoad.Unavailable)).state.value,
        )
        assertEquals(
            SessionGateState.Problem(GateProblem.NotSetUp),
            gate(FakeOpening(), arrayOf("open_session")).state.value,
        )
        assertEquals(
            SessionGateState.Problem(GateProblem.NoCounters),
            gate(FakeOpening(counters = RowsLoad.Loaded(emptyList(), false))).state.value,
        )
    }
}
