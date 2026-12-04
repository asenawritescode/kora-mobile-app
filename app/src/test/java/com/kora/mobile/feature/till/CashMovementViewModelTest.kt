package com.kora.mobile.feature.till

import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.till.Direction
import com.kora.mobile.domain.till.OperationRef
import com.kora.mobile.feature.till.MeaningFixtures.without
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

/** Records what the cash drawer was sent and answers with [answer]. */
class FakeCashDrawer(
    var answer: (OperationRef) -> ExecuteResult = { ExecuteResult.Completed(JSONObject()) },
) : CashDrawer {
    val sent = mutableListOf<Triple<String, JSONObject, String>>()

    override suspend fun send(
        operation: OperationRef,
        body: JSONObject,
        key: String,
    ): ExecuteResult {
        sent += Triple(operation.ref, body, key)
        return answer(operation)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CashMovementViewModelTest {
    private val session = JSONObject().put("name", "SESSION-1")

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun options(vararg without: String) =
        TillFixtures.contract(*without).let { cashOptions(it.operations, it.saleContext, session) }

    private fun model(
        drawer: FakeCashDrawer,
        vararg without: String,
    ) = CashMovementViewModel(drawer, options(*without), TillFixtures.currency)

    @Test fun eachDirectionUsesItsOwnOperationAndReasons() {
        val found = options()
        assertEquals(listOf(Direction.Out, Direction.In), found.map { it.direction })
        val refs = found.map { it.movement.operation.ref }
        assertTrue(refs[0].endsWith("~record_pay_out"))
        assertTrue(refs[1].endsWith("~record_pay_in"))
        val vm = model(FakeCashDrawer())
        assertEquals(listOf("Stock purchase", "Transport", "Wages", "Owner took cash", "Other"), vm.state.value.reasons)
        vm.onDirection(Direction.In)
        assertEquals(listOf("Change from the bank", "Owner added cash", "Other"), vm.state.value.reasons)
    }

    @Test fun payOutSendsTheTypedInputsAndIsRecorded() {
        val drawer = FakeCashDrawer()
        val vm = model(drawer)
        vm.onAmount("500")
        vm.onReason("Transport")
        vm.onNote("Boda to collect stock")
        vm.onRecord()
        val (ref, body, _) = drawer.sent.single()
        assertTrue(ref.endsWith("~record_pay_out"))
        assertEquals("SESSION-1", body.getString("till_session"))
        assertEquals(500, body.getInt("amount"))
        assertEquals("Transport", body.getString("reason"))
        assertEquals("Boda to collect stock", body.getString("note"))
        assertFalse(body.has("direction"))
        val recorded = vm.state.value.recorded!!
        assertEquals(Direction.Out, recorded.direction)
        assertEquals(500L, recorded.amount.minor)
        assertFalse(vm.state.value.busy)
    }

    @Test fun payInUsesThePayInOperationAndNeedsNoNote() {
        val drawer = FakeCashDrawer()
        val vm = model(drawer)
        vm.onDirection(Direction.In)
        vm.onAmount("1200")
        vm.onReason("Change from the bank")
        vm.onRecord()
        val (ref, body, _) = drawer.sent.single()
        assertTrue(ref.endsWith("~record_pay_in"))
        assertFalse(body.has("note"))
        val recorded = vm.state.value.recorded!!
        assertEquals(Direction.In, recorded.direction)
    }

    @Test fun anAmountOverTheLimitShowsTheEnginesRefusalAndNothingElse() {
        val message = "Pay-outs over KES 1,000 need the owner."
        val drawer = FakeCashDrawer { ExecuteResult.Refused(KoraError("rejected", message)) }
        val vm = model(drawer)
        vm.onAmount("5000")
        vm.onReason("Wages")
        vm.onRecord()
        assertEquals(CashProblem.Refused(message), vm.state.value.problem)
        assertNull(vm.state.value.recorded)
        assertFalse(vm.state.value.busy)
        assertEquals("5000", vm.state.value.amount)
    }

    @Test fun offlineAsksForAConnectionAndARetryKeepsTheKey() {
        val drawer = FakeCashDrawer { ExecuteResult.NeedsConnection }
        val vm = model(drawer)
        vm.onAmount("200")
        vm.onReason("Other")
        vm.onRecord()
        assertEquals(CashProblem.NeedsConnection, vm.state.value.problem)
        assertNull(vm.state.value.recorded)
        vm.onRecord()
        assertEquals(drawer.sent[0].third, drawer.sent[1].third)
    }

    @Test fun aChangedInputStartsANewIntentAndAConfirmedOneEndsIt() {
        val drawer = FakeCashDrawer { ExecuteResult.NotFinished }
        val vm = model(drawer)
        vm.onAmount("200")
        vm.onReason("Other")
        vm.onRecord()
        assertEquals(CashProblem.NotConfirmed, vm.state.value.problem)
        vm.onRecord()
        vm.onAmount("300")
        vm.onRecord()
        assertEquals(drawer.sent[0].third, drawer.sent[1].third)
        assertNotEquals(drawer.sent[0].third, drawer.sent[2].third)
        drawer.answer = { ExecuteResult.Completed(JSONObject()) }
        vm.onRecord()
        vm.onRecordedShown()
        vm.onAmount("300")
        vm.onReason("Other")
        vm.onRecord()
        assertNotEquals(drawer.sent[3].third, drawer.sent[4].third)
    }

    @Test fun anIncompleteFormSendsNothing() {
        val drawer = FakeCashDrawer()
        val vm = model(drawer)
        vm.onRecord()
        assertTrue(vm.state.value.amountError)
        assertTrue(vm.state.value.reasonError)
        vm.onAmount("0")
        vm.onReason("Other")
        vm.onRecord()
        assertTrue(vm.state.value.amountError)
        assertFalse(vm.state.value.reasonError)
        assertTrue(drawer.sent.isEmpty())
    }

    @Test fun aShopWithOnlyPayOutOffersNoDirectionSwitch() {
        val vm = model(FakeCashDrawer(), "record_pay_in", "record_cash_movement")
        assertEquals(listOf(Direction.Out), vm.state.value.directions)
    }

    @Test fun aShopWithoutAnyCashOperationHasNoOptionsAndNoMenuRow() {
        val none = arrayOf("record_pay_in", "record_pay_out", "record_cash_movement")
        assertTrue(options(*none).isEmpty())
        val contract = TillFixtures.contract(*none)
        assertFalse(TillMenuItem.Cash in tillMenuItems(contract, false, TillMenuItem.entries.toSet()))
    }

    @Test fun theSharedDirectionOperationServesBothWaysWhenThereAreNoOwnOnes() {
        val found = options("record_pay_in", "record_pay_out")
        assertEquals(listOf(Direction.Out, Direction.In), found.map { it.direction })
        val drawer = FakeCashDrawer()
        val vm = CashMovementViewModel(drawer, found, TillFixtures.currency)
        vm.onDirection(Direction.In)
        vm.onAmount("50")
        vm.onReason("Owner added cash")
        vm.onRecord()
        val body = drawer.sent.single().second
        assertEquals("In", body.getString("direction"))
    }

    @Test fun theDirectionValueSentIsTheOneTheEnginePublished() {
        val neutral = MeaningFixtures.neutral(MeaningFixtures.full().without("record_pay_in", "record_pay_out"))
        val contract = MeaningFixtures.find(neutral.catalog, neutral.manifest).contract
        val found = cashOptions(contract.operations, contract.saleContext, session)
        val drawer = FakeCashDrawer()
        val vm = CashMovementViewModel(drawer, found, TillFixtures.currency)
        vm.onAmount("50")
        vm.onReason("Owner took cash")
        vm.onRecord()
        val body = drawer.sent.single().second
        assertEquals("A", body.getString("direction"))
    }

    @Test fun withoutPublishedMeaningsThereIsNoCashMenuRowAndNothingBreaks() {
        val json = MeaningFixtures.full().withoutMeanings()
        val contract = MeaningFixtures.find(json).contract
        assertTrue(cashOptions(contract.operations, contract.saleContext, session).isEmpty())
        assertFalse(TillMenuItem.Cash in tillMenuItems(contract, false, TillMenuItem.entries.toSet()))
    }

    @Test fun menuRowsAppearOnlyWithTheirOperationAndAScreen() {
        val full = TillFixtures.contract()
        val all = TillMenuItem.entries.toSet() - TillMenuItem.Waiting
        assertEquals(
            listOf(TillMenuItem.Cash, TillMenuItem.Refund, TillMenuItem.Held, TillMenuItem.Report, TillMenuItem.Close),
            tillMenuItems(full, true, all),
        )
        assertEquals(listOf(TillMenuItem.Cash), tillMenuItems(full, true, setOf(TillMenuItem.Cash)))
        val bare = TillFixtures.contract("return_sale", "close_session", "hold_sale", "delete_held_sale")
        assertEquals(listOf(TillMenuItem.Cash, TillMenuItem.Report), tillMenuItems(bare, true, all))
        val waiting = tillMenuItems(full, true, all + TillMenuItem.Waiting)
        assertEquals(
            listOf(TillMenuItem.Held, TillMenuItem.Waiting, TillMenuItem.Report, TillMenuItem.Close),
            waiting.takeLast(4),
        )
    }

    @Test fun theSummaryReadsTheSessionRowAndSkipsWhatItLacks() {
        val row = JSONObject().put("creation", "2026-11-18 07:58:00").put("opening_float", "2000.00")
        val summary = tillMenuSummary(row, "Joseph K.", TillFixtures.currency, TillFixtures.clock)
        assertEquals(TillMenuSummary("07:58", "Joseph K.", "KES 2,000"), summary)
        val bare = tillMenuSummary(session, " ", TillFixtures.currency, TillFixtures.clock)
        assertEquals(TillMenuSummary(null, null, null), bare)
    }
}
