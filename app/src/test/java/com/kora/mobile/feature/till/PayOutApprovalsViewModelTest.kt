package com.kora.mobile.feature.till

import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.till.OwnerApprovals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The owner's list of waiting pay-outs: read it, approve, decline with a note, and the failures. */
private const val CANCELLED_MESSAGE = "Only a waiting pay-out request can be approved"

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PayOutApprovalsViewModelTest {
    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun model(
        drawer: FakeCashDrawer,
        requests: FakeRequests,
        vararg without: String,
    ): PayOutApprovalsViewModel {
        val owner = OwnerApprovals.resolve(ApprovalFixtures.catalog(ApprovalFixtures.Who.Owner, *without))!!
        val parts = OwnerParts(owner.approve, owner.decline, owner.movementField)
        return PayOutApprovalsViewModel(requests, drawer, parts, TillFixtures.currency, TillFixtures.clock)
    }

    private fun PayOutApprovalsViewModel.requests() = state.value.requests

    private fun PayOutApprovalsViewModel.declining() = state.value.declining?.id

    private fun waiting(vararg names: String) =
        FakeRequests(RequestsRead.Rows(names.map { ApprovalFixtures.waitingRow(it) }))

    @Test fun theListShowsAmountReasonCashierRegisterAndAge() {
        val vm = model(FakeCashDrawer(), waiting("CMOV-1"))
        vm.onRefresh()
        val row = vm.requests().single()
        assertEquals(1500L, row.amount.minor)
        assertEquals("Transport", row.reason)
        assertEquals("Joseph K.", row.cashier)
        assertEquals("Counter 1", row.register)
        assertEquals(8L, row.waitedMinutes)
        assertFalse(vm.state.value.loading)
    }

    @Test fun anEmptyListIsNotAnError() {
        val vm = model(FakeCashDrawer(), waiting())
        vm.onRefresh()
        assertTrue(vm.requests().isEmpty())
        assertNull(vm.state.value.loadProblem)
    }

    @Test fun approvingSendsOnlyTheRequestAndTakesItOffTheList() {
        val drawer = FakeCashDrawer()
        val requests = waiting("CMOV-1", "CMOV-2")
        val vm = model(drawer, requests)
        vm.onRefresh()
        requests.answer = RequestsRead.Rows(listOf(ApprovalFixtures.waitingRow("CMOV-2")))
        vm.onApprove("CMOV-1")
        val (ref, body, _) = drawer.sent.single()
        assertTrue(ref.endsWith("~approve_pay_out"))
        assertEquals(setOf("movement"), body.keys().asSequence().toSet())
        assertEquals("CMOV-1", body.getString("movement"))
        val after = vm.state.value
        assertEquals(listOf("CMOV-2"), after.requests.map { it.id })
        assertEquals(DecisionDone(true, Money(1500)), after.done)
        assertNull(vm.state.value.deciding)
    }

    @Test fun decliningAsksForAnOptionalNoteThenSendsIt() {
        val drawer = FakeCashDrawer()
        val vm = model(drawer, waiting("CMOV-1"))
        vm.onRefresh()
        vm.onDecline("CMOV-1")
        assertEquals("CMOV-1", vm.declining())
        assertTrue(drawer.sent.isEmpty())
        vm.onNote("  Not today  ")
        vm.onDeclineConfirm()
        val (ref, body, _) = drawer.sent.single()
        assertTrue(ref.endsWith("~decline_pay_out"))
        assertEquals("CMOV-1", body.getString("movement"))
        assertEquals("Not today", body.getString("note"))
        assertNull(vm.declining())
        assertEquals(DecisionDone(false, Money(1500)), vm.state.value.done)
    }

    @Test fun decliningWithoutANoteSendsNoNote() {
        val drawer = FakeCashDrawer()
        val vm = model(drawer, waiting("CMOV-1"))
        vm.onRefresh()
        vm.onDecline("CMOV-1")
        vm.onDeclineConfirm()
        val body = drawer.sent.single().second
        assertFalse(body.has("note"))
    }

    @Test fun noDeclineIsOfferedWhenTheEngineDoesNotPublishIt() {
        val drawer = FakeCashDrawer()
        val vm = model(drawer, waiting("CMOV-1"), "decline_pay_out")
        vm.onRefresh()
        assertFalse(vm.state.value.canDecline)
        vm.onDecline("CMOV-1")
        assertNull(vm.declining())
        assertTrue(drawer.sent.isEmpty())
    }

    @Test fun offlineKeepsTheRequestAndARetryKeepsTheKey() {
        val drawer = FakeCashDrawer { ExecuteResult.NeedsConnection }
        val vm = model(drawer, waiting("CMOV-1"))
        vm.onRefresh()
        vm.onApprove("CMOV-1")
        assertEquals(CashProblem.NeedsConnection, vm.state.value.problem)
        assertEquals(1, vm.requests().size)
        vm.onApprove("CMOV-1")
        assertEquals(2, drawer.sent.size)
        assertEquals(drawer.sent[0].third, drawer.sent[1].third)
    }

    @Test fun aRequestTheCashierCancelledShowsTheEnginesRefusalAndLeavesTheList() {
        val drawer = FakeCashDrawer { ExecuteResult.Refused(KoraError("rejected", CANCELLED_MESSAGE)) }
        val requests = waiting("CMOV-1")
        val vm = model(drawer, requests)
        vm.onRefresh()
        requests.answer = RequestsRead.Rows(emptyList())
        vm.onApprove("CMOV-1")
        assertEquals(CashProblem.Refused(CANCELLED_MESSAGE), vm.state.value.problem)
        assertTrue(vm.requests().isEmpty())
    }

    @Test fun anUnreachableEngineSaysSoAndKeepsWhatWasShown() {
        val requests = waiting("CMOV-1")
        val vm = model(FakeCashDrawer(), requests)
        vm.onRefresh()
        requests.answer = RequestsRead.NeedsConnection
        vm.onRefresh()
        assertEquals(ApprovalsLoadProblem.NeedsConnection, vm.state.value.loadProblem)
        assertEquals(1, vm.requests().size)
    }

    @Test fun aNotificationReadsTheListAgainOnlyWhenItChanges() {
        val requests = waiting()
        val vm = model(FakeCashDrawer(), requests)
        vm.onNotice("N-1")
        vm.onNotice("N-1")
        assertEquals(0, requests.reads)
        vm.onNotice("N-2")
        assertEquals(1, requests.reads)
    }
}
