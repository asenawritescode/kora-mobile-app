package com.kora.mobile.feature.till

import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.feature.till.MeaningFixtures.withoutMeanings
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
class CloseTillViewModelTest {
    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun model(
        desk: FakeClosing = FakeClosing(),
        vararg without: String,
    ): CloseTillViewModel {
        val close = CloseFixtures.contract(*without).operations.close!!
        val setup = CloseSetup(close, CloseFixtures.session, TillFixtures.currency, "Joseph K.", "07:58")
        return CloseTillViewModel(desk, setup, TillFixtures.clock)
    }

    private val CloseTillViewModel.ui get() = state.value

    private val FakeClosing.body get() = sent.single().first

    private val FakeClosing.keys get() = sent.map { it.second }.toSet()

    private fun JSONObject.keyNames() = keys().asSequence().toSet()

    private fun CloseTillViewModel.countAndCompare(counted: String) {
        onCount(counted)
        onNext()
    }

    @Test fun theCountIsBlindAndTheDifferenceFollowsIt() {
        val vm = model()
        vm.onCount("19520")
        assertEquals(CloseStep.Count, vm.state.value.step)
        assertNull(vm.state.value.cash)
        vm.onNext()
        val state = vm.state.value
        assertEquals(CloseStep.Difference, state.step)
        assertEquals(19720L, state.cash?.expected?.minor)
        assertEquals(19520L, state.cash?.counted?.minor)
        assertEquals(-200L, state.cash?.difference?.minor)
        assertEquals(64, state.salesCount)
        assertEquals(
            ExpectedKind.entries,
            state.cash?.terms?.map { it.kind },
        )
    }

    @Test fun overAndShortBothAskWhyAndAMatchDoesNot() {
        val cases = mapOf("19520" to -200L, "19900" to 180L, "19720" to 0L)
        cases.forEach { (counted, difference) ->
            val vm = model()
            vm.countAndCompare(counted)
            val cash = vm.ui.cash
            assertEquals(difference, cash?.difference?.minor)
            assertEquals(difference != 0L, vm.state.value.needsReason)
        }
    }

    @Test fun anEmptyCountStaysOnTheCountWithAnError() {
        val vm = model()
        vm.onNext()
        assertTrue(vm.state.value.countError)
        assertEquals(CloseStep.Count, vm.state.value.step)
        vm.onCount("0")
        assertFalse(vm.state.value.countError)
        vm.onNext()
        assertEquals(CloseStep.Difference, vm.state.value.step)
    }

    @Test fun recountGoesBackKeepingTheCount() {
        val vm = model()
        vm.countAndCompare("19520")
        vm.onRecount()
        assertEquals(CloseStep.Count, vm.state.value.step)
        assertEquals("19520", vm.state.value.counted)
    }

    @Test fun closeSendsTheCountTheReasonAndWhatIsLeftInTheDrawer() {
        val desk = FakeClosing()
        val vm = model(desk)
        vm.countAndCompare("19520")
        vm.onReason("Wrong change given")
        vm.onNote("Gave 500 for 300")
        vm.onLeft("2000")
        vm.onClose()
        val body = desk.body
        assertEquals("SHIFT-0007", body.getString("shift"))
        assertEquals(19520, body.getInt("closing_count"))
        assertEquals("Wrong change given", body.getString("difference_reason"))
        assertEquals("Gave 500 for 300", body.getString("difference_note"))
        assertEquals(2000, body.getInt("left_in_drawer"))
        assertFalse(body.has("held"))
    }

    @Test fun heldSalesAreKeptOrVoidedAndAnUntouchedOneIsKept() {
        val held = listOf(CloseFixtures.heldRow("SALE-1", "Mama Njeri", 450), CloseFixtures.heldRow("SALE-2", "", 450))
        val desk = FakeClosing(preview = ClosePreview(CloseFixtures.expected, held, 64, "Counter 1"))
        val vm = model(desk)
        vm.countAndCompare("19720")
        assertEquals(listOf("Mama Njeri", "SALE-2"), vm.ui.held.map { it.name })
        vm.onHeld("SALE-2", true)
        vm.onClose()
        val entries = desk.body.getJSONArray("held")
        assertEquals(2, entries.length())
        assertEquals("""{"sale":"SALE-1","action":"Keep"}""", entries.getJSONObject(0).toString().replace(" ", ""))
        assertEquals("Void", entries.getJSONObject(1).getString("action"))
        assertEquals("SALE-2", entries.getJSONObject(1).getString("sale"))
    }

    @Test fun theKeepAndVoidValuesSentAreTheOnesTheEnginePublished() {
        val neutral = MeaningFixtures.neutral()
        val contract = MeaningFixtures.find(neutral.catalog, neutral.manifest).contract
        val setup = CloseSetup(contract.operations.close!!, CloseFixtures.session, TillFixtures.currency, null, null)
        val held = listOf(CloseFixtures.heldRow("SALE-1", "Mama Njeri", 450), CloseFixtures.heldRow("SALE-2", "", 450))
        val desk = FakeClosing(preview = ClosePreview(CloseFixtures.expected, held, 64, "Counter 1"))
        val vm = CloseTillViewModel(desk, setup, TillFixtures.clock)
        vm.countAndCompare("19720")
        vm.onHeld("SALE-2", true)
        vm.onClose()
        val entries = desk.body.getJSONArray("held")
        assertEquals("B", entries.getJSONObject(0).getString("action"))
        assertEquals("A", entries.getJSONObject(1).getString("action"))
    }

    @Test fun withoutPublishedMeaningsTheCloseOffersNoKeepOrVoidStepAndStillCloses() {
        val json = MeaningFixtures.full().withoutMeanings()
        val ops = MeaningFixtures.find(json).contract.operations
        val close = ops.close!!
        val held = listOf(CloseFixtures.heldRow("SALE-1", "Mama Njeri", 450))
        val desk = FakeClosing(preview = ClosePreview(CloseFixtures.expected, held, 64, "Counter 1"))
        val setup = CloseSetup(close, CloseFixtures.session, TillFixtures.currency, null, null)
        val vm = CloseTillViewModel(desk, setup, TillFixtures.clock)
        vm.countAndCompare("19720")
        assertTrue(vm.ui.held.isEmpty())
        vm.onClose()
        assertFalse(desk.body.has("held"))
    }

    @Test fun aTillWithNoHeldSalesSendsNoHeldList() {
        val desk = FakeClosing()
        val vm = model(desk)
        vm.countAndCompare("19720")
        assertTrue(vm.ui.held.isEmpty())
        vm.onClose()
        assertFalse(desk.body.has("held"))
    }

    @Test fun aWaitingPayOutRequestRefusesTheCloseAndTheEnginesWordsAreShown() {
        val words = "A pay-out request is still waiting. Cancel it or wait for the answer."
        val desk = FakeClosing(answer = { ExecuteResult.Refused(KoraError("rejected", words)) })
        val vm = model(desk)
        vm.countAndCompare("19720")
        vm.onClose()
        val state = vm.state.value
        assertEquals(CloseProblem.Refused(words), state.problem)
        assertEquals(CloseStep.Difference, state.step)
        assertFalse(state.busy)
        assertEquals(0, desk.reads)
    }

    @Test fun aRefusalWithoutAReasonFlagsTheReasonCard() {
        val refusal = ExecuteResult.Refused(KoraError("rejected", "Pick a reason before closing."))
        val desk = FakeClosing(answer = { refusal })
        val vm = model(desk)
        vm.countAndCompare("19000")
        vm.onClose()
        assertTrue(vm.state.value.reasonError)
        vm.onReason("Don't know")
        assertFalse(vm.state.value.reasonError)
    }

    @Test fun offlineAsksForAConnectionAndARetryKeepsTheKey() {
        var online = false
        val desk =
            FakeClosing(
                answer = { if (online) ExecuteResult.Completed(JSONObject()) else ExecuteResult.NeedsConnection },
            )
        val vm = model(desk)
        vm.countAndCompare("19720")
        vm.onClose()
        assertEquals(CloseProblem.NeedsConnection, vm.state.value.problem)
        assertEquals(CloseStep.Difference, vm.state.value.step)
        vm.onClose()
        online = true
        vm.onClose()
        assertEquals(1, desk.keys.size)
        assertEquals(3, desk.sent.size)
        assertNull(vm.state.value.problem)
        assertEquals(CloseStep.Report, vm.state.value.step)
    }

    @Test fun aChangedInputIsANewIntentAndANotFinishedAnswerRetriesTheSame() {
        val desk = FakeClosing(answer = { ExecuteResult.NotFinished })
        val vm = model(desk)
        vm.countAndCompare("19520")
        vm.onClose()
        assertEquals(CloseProblem.NotConfirmed, vm.state.value.problem)
        vm.onClose()
        vm.onReason("Don't know")
        vm.onClose()
        val keys = desk.sent.map { it.second }
        assertEquals(keys[0], keys[1])
        assertNotEquals(keys[1], keys[2])
    }

    @Test fun aClosedTillShowsTheZReportThenDoneThenTheClosedPage() {
        val vm = model()
        vm.countAndCompare("19520")
        vm.onReason("Wrong change given")
        vm.onLeft("2000")
        vm.onClose()
        val state = vm.state.value
        assertEquals(CloseStep.Report, state.step)
        val report = state.report!!
        assertEquals("Z-0112", report.number)
        assertEquals("21:06", state.closed?.time)
        assertEquals("Counter 1", state.closed?.counter)
        assertEquals(2000L, state.closed?.left?.minor)
        vm.onReportDone()
        assertEquals(CloseStep.Closed, vm.state.value.step)
        vm.onSeeReport()
        assertEquals(CloseStep.Report, vm.state.value.step)
    }

    @Test fun aCashierSeesTheZReportWithoutThePartsOnlyTheOwnerReads() {
        val cashier = CloseFixtures.fullReport.copy(sales = null, payouts = null, methods = null, refunds = null)
        val vm = model(FakeClosing(report = cashier))
        vm.countAndCompare("19520")
        vm.onClose()
        val report = vm.state.value.report!!
        assertTrue(report.methods.isEmpty())
        assertTrue(report.payouts.isEmpty())
        assertEquals(33940L, report.salesTotal?.minor)
        assertEquals(230L, report.refunds?.amount?.minor)
        assertNull(report.refunds?.label)
    }

    @Test fun aReportWithNothingToShowGoesStraightToTheClosedPage() {
        val vm = model(FakeClosing(report = ReportRows()))
        vm.countAndCompare("19720")
        vm.onClose()
        assertEquals(CloseStep.Closed, vm.state.value.step)
        assertNull(vm.state.value.report)
        vm.onSeeReport()
        assertEquals(CloseStep.Closed, vm.state.value.step)
    }

    @Test fun withoutAnExpectedCashQueryThereIsNothingToCompareAndNoReasonIsAsked() {
        val vm = model(FakeClosing(preview = ClosePreview(counter = "Counter 1")))
        vm.countAndCompare("19520")
        assertNull(vm.ui.cash?.expected)
        assertNull(vm.ui.cash?.difference)
        assertFalse(vm.state.value.needsReason)
    }

    @Test fun aShopWhoseCloseTakesNoHeldListOrDifferenceInputsSendsOnlyTheCount() {
        val close = CloseFixtures.contract().operations.close!!
        assertTrue(close.held != null)
        val bare = close.copy(difference = emptyMap(), differenceReasons = emptyList(), held = null)
        val held = listOf(CloseFixtures.heldRow("S", "A", 1))
        val desk = FakeClosing(preview = ClosePreview(CloseFixtures.expected, held))
        val setup = CloseSetup(bare, CloseFixtures.session, TillFixtures.currency, null, null)
        val vm = CloseTillViewModel(desk, setup, TillFixtures.clock)
        vm.countAndCompare("19520")
        assertFalse(vm.state.value.needsReason)
        vm.onClose()
        assertEquals(setOf("shift", "closing_count"), desk.body.keyNames())
    }

    @Test fun theXReportReadsTotalsAndHidesItselfWhenThereAreNone() {
        val open = CloseFixtures.fullReport.copy(closed = null)
        val shown = XReportViewModel({ open }, TillFixtures.currency, "Joseph K.")
        shown.load()
        val loaded = shown.state.value as XReportState.Loaded
        assertFalse(loaded.report.closed)
        assertEquals(64, loaded.report.salesCount)
        assertEquals(2, loaded.report.held)
        val none = XReportViewModel({ ReportRows() }, TillFixtures.currency, null)
        none.load()
        assertEquals(XReportState.Unavailable, none.state.value)
    }
}
