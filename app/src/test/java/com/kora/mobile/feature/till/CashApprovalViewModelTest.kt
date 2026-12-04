package com.kora.mobile.feature.till

import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.till.Direction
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The cashier's side of a pay-out over the limit: ask, wait, cancel, and read the answer. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CashApprovalViewModelTest {
    private val overTheLimit = KoraError("rejected", "Over the limit. Ask for approval.")

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun model(
        drawer: FakeCashDrawer,
        requests: FakeRequests = FakeRequests(),
        who: ApprovalFixtures.Who = ApprovalFixtures.Who.Cashier,
    ): CashMovementViewModel {
        val (options, parts) = ApprovalFixtures.parts(ApprovalFixtures.catalog(who), requests)
        return CashMovementViewModel(drawer, options, TillFixtures.currency, parts)
    }

    /** A drawer that refuses the direct pay-out as the Engine does over the limit and accepts everything else. */
    private fun limitedDrawer() =
        FakeCashDrawer {
            if (it.ref.endsWith("~record_pay_out")) {
                ExecuteResult.Refused(overTheLimit)
            } else {
                ExecuteResult.Completed(JSONObject())
            }
        }

    private fun CashMovementViewModel.onlyRequest() = state.value.requests.single()

    private fun CashMovementViewModel.requestCount() = state.value.requests.size

    private fun CashMovementViewModel.fillOverTheLimit() {
        onAmount("1500")
        onReason("Transport")
        onNote("Boda to collect stock")
    }

    @Test fun askingIsOfferedOnlyAfterTheEngineRefusesThePayOut() {
        val vm = model(limitedDrawer())
        vm.fillOverTheLimit()
        assertFalse(vm.state.value.canAsk)
        vm.onRecord()
        assertTrue(vm.state.value.canAsk)
        assertEquals(overTheLimit.message, (vm.state.value.problem as CashProblem.Refused).message)
        vm.onAmount("900")
        assertFalse(vm.state.value.canAsk)
    }

    @Test fun askingSendsTheSameAmountReasonAndNoteToTheRequestOperation() {
        val drawer = limitedDrawer()
        val vm = model(drawer)
        vm.fillOverTheLimit()
        vm.onRecord()
        vm.onAsk()
        val (ref, body, _) = drawer.sent.last()
        assertTrue(ref.endsWith("~request_pay_out"))
        assertEquals("SESSION-1", body.getString("till_session"))
        assertEquals(1500, body.getInt("amount"))
        assertEquals("Transport", body.getString("reason"))
        assertEquals("Boda to collect stock", body.getString("note"))
        assertFalse(body.has("direction"))
        assertEquals("", vm.state.value.amount)
        assertFalse(vm.state.value.canAsk)
        assertEquals(null, vm.state.value.recorded)
    }

    @Test fun theWaitingRequestShowsAfterAskingAndCanBeCancelled() {
        val drawer = limitedDrawer()
        val requests = FakeRequests(RequestsRead.Rows(listOf(ApprovalFixtures.requestRow("CMOV-1", "Waiting"))))
        val vm = model(drawer, requests)
        vm.fillOverTheLimit()
        vm.onRecord()
        vm.onAsk()
        val waiting = vm.onlyRequest()
        assertEquals(RequestStatus.Waiting, waiting.status)
        assertEquals(1500L, waiting.amount.minor)
        requests.answer = RequestsRead.Rows(listOf(ApprovalFixtures.requestRow("CMOV-1", "Cancelled")))
        vm.onCancelRequest(waiting.id)
        val (ref, body, _) = drawer.sent.last()
        assertTrue(ref.endsWith("~cancel_pay_out_request"))
        assertEquals("CMOV-1", body.getString("movement"))
        assertEquals(RequestStatus.Cancelled, vm.onlyRequest().status)
        assertEquals(null, vm.state.value.cancelling)
    }

    @Test fun anApprovedAnswerIsReadOnEntryAndOnRefresh() {
        val requests = FakeRequests(RequestsRead.Rows(listOf(ApprovalFixtures.requestRow("CMOV-1", "Waiting"))))
        val vm = model(FakeCashDrawer(), requests)
        vm.onRefresh()
        assertEquals(RequestStatus.Waiting, vm.onlyRequest().status)
        requests.answer = RequestsRead.Rows(listOf(ApprovalFixtures.requestRow("CMOV-1", "Approved")))
        vm.onRefresh()
        assertEquals(RequestStatus.Approved, vm.onlyRequest().status)
        assertEquals(2, requests.reads)
        assertFalse(vm.state.value.refreshing)
    }

    @Test fun aDeclinedAnswerCarriesTheOwnersNote() {
        val row = ApprovalFixtures.requestRow("CMOV-2", "Declined", decisionNote = "Not today, ask me tomorrow")
        val vm = model(FakeCashDrawer(), FakeRequests(RequestsRead.Rows(listOf(row))))
        vm.onRefresh()
        val declined = vm.onlyRequest()
        assertEquals(RequestStatus.Declined, declined.status)
        assertEquals("Not today, ask me tomorrow", declined.decisionNote)
    }

    @Test fun aNotificationReadsTheRequestsOnlyWhenItChanges() {
        val requests = FakeRequests()
        val vm = model(FakeCashDrawer(), requests)
        vm.onNotice("N-1")
        assertEquals(0, requests.reads)
        vm.onNotice("N-1")
        assertEquals(0, requests.reads)
        vm.onNotice("N-2")
        assertEquals(1, requests.reads)
    }

    @Test fun offlineKeepsTheFormAndARetryKeepsTheKey() {
        val drawer = FakeCashDrawer { ExecuteResult.NeedsConnection }
        val vm = model(drawer)
        vm.fillOverTheLimit()
        vm.onRecord()
        drawer.answer = { ExecuteResult.Refused(overTheLimit) }
        vm.onRecord()
        drawer.answer = { ExecuteResult.NeedsConnection }
        vm.onAsk()
        assertEquals(CashProblem.NeedsConnection, vm.state.value.problem)
        assertEquals("1500", vm.state.value.amount)
        vm.onAsk()
        val asks = drawer.sent.filter { it.first.endsWith("~request_pay_out") }
        assertEquals(2, asks.size)
        assertEquals(asks[0].third, asks[1].third)
        assertNotEquals(asks[0].third, drawer.sent.first { it.first.endsWith("~record_pay_out") }.third)
    }

    @Test fun aChangedRequestStartsANewIntent() {
        val drawer = FakeCashDrawer { ExecuteResult.NotFinished }
        val vm = model(drawer)
        vm.fillOverTheLimit()
        vm.onAsk()
        vm.onAmount("1600")
        vm.onAsk()
        val keys = drawer.sent.map { it.third }
        assertEquals(2, keys.toSet().size)
    }

    @Test fun aCashierWhoseShopHasNoApprovalNeverSeesAskingOrRequests() {
        val vm = model(limitedDrawer(), who = ApprovalFixtures.Who.Nobody)
        vm.fillOverTheLimit()
        vm.onRecord()
        assertFalse(vm.state.value.canAsk)
        assertFalse(vm.state.value.tracksRequests)
        vm.onRefresh()
        vm.onAsk()
        assertEquals(0, vm.requestCount())
    }

    @Test fun aRefusedAskShowsTheEnginesWordsAndDoesNotOfferAskingAgain() {
        val drawer = FakeCashDrawer { ExecuteResult.Refused(KoraError("rejected", "Till is not open for you")) }
        val vm = model(drawer)
        vm.fillOverTheLimit()
        vm.onAsk()
        assertEquals(CashProblem.Refused("Till is not open for you"), vm.state.value.problem)
        assertFalse(vm.state.value.canAsk)
        assertEquals(Direction.Out, vm.state.value.direction)
    }
}
