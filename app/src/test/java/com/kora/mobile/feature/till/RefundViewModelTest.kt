package com.kora.mobile.feature.till

import com.kora.mobile.domain.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class RefundViewModelTest {
    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun refund(source: FakeRefundSource = FakeRefundSource()): RefundViewModel =
        RefundViewModel(
            source,
            RefundParts(RefundFixtures.refund(), RefundFixtures.currency, RefundFixtures.session),
            RefundFixtures.clock,
        )

    private val RefundViewModel.ui get() = state.value
    private val RefundViewModel.sale get() = (ui.lookup as RefundLookup.Found).sale

    private fun RefundViewModel.find(receipt: String = "S-0427") {
        onReceiptChange(receipt)
        onFind()
    }

    private fun RefundViewModel.tick(vararg ids: String) = ids.forEach(::onToggleLine)

    @Test fun findsASaleByItsNumberAfterAShortPause() =
        runTest {
            val source = FakeRefundSource()
            val vm = refund(source)
            vm.onReceiptChange(" S-0427 ")
            advanceUntilIdle()
            assertEquals(listOf("S-0427"), source.finds)
            val sale = vm.sale
            assertEquals("S-0427", sale.number)
            assertEquals(SaleWhen.Today("11:52"), sale.whenSold)
            assertEquals("Cash", sale.method)
            assertEquals("Grace Wanjiku", sale.customer)
            assertEquals("Joseph K.", sale.cashier)
            assertEquals(listOf("Cooking oil 1 L", "Unga 2 kg", "Bar soap"), sale.lines.map { it.item })
            assertEquals(listOf(Money(330), Money(460), Money(120)), sale.lines.map { it.amount })
            assertTrue(sale.lines.none { it.selected })
        }

    @Test fun anUnknownNumberIsNotFound() {
        val vm = refund()
        vm.find("S-9999")
        assertEquals(RefundLookup.NotFound, vm.ui.lookup)
        vm.onRefund()
        assertNull(vm.ui.problem)
    }

    @Test fun theCashierNameShowsOnlyWhenTheEngineSendsIt() {
        val vm = refund(FakeRefundSource(mapOf("S-0427" to RefundFixtures.found(withOwnerName = false))))
        vm.find()
        assertNull(vm.sale.cashier)
    }

    @Test fun aLineWithNothingLeftIsNotOffered() {
        val lines = RefundFixtures.saleLines().also { it[1].put("remaining_quantity", 0) }
        val vm = refund(FakeRefundSource(mapOf("S-0427" to RefundFixtures.found(lines = lines))))
        vm.find()
        assertEquals(listOf("L1", "L3"), vm.sale.lines.map { it.id })
    }

    @Test fun onlyTheTickedLinesAreRefundedInCash() {
        val source = FakeRefundSource()
        val vm = refund(source)
        vm.find()
        vm.tick("L1", "L3")
        vm.onReason("Damaged")
        assertEquals(Money(450), vm.ui.total)
        vm.onRefund()
        val input = source.sent.single().first
        assertEquals("S-0427", input.getString("return_against"))
        assertEquals("Damaged", input.getString("reason"))
        assertEquals(false, input.getBoolean("restock"))
        assertEquals("TS-1", input.getString("till_session"))
        assertEquals("Main", input.getString("location"))
        assertEquals("REG-1", input.getString("register"))
        val items = input.getJSONArray("items")
        val names = (0 until items.length()).map { items.getJSONObject(it).getString("item") }
        assertEquals(listOf("Cooking oil 1 L", "Bar soap"), names)
        assertEquals(330, items.getJSONObject(0).getInt("unit_price"))
        val payment = input.getJSONArray("payments").getJSONObject(0)
        assertEquals("Cash", payment.getString("method"))
        assertEquals(450, payment.getInt("amount"))
    }

    @Test fun restockIsSentOnlyWhenTicked() {
        val source = FakeRefundSource()
        val vm = refund(source)
        vm.find()
        vm.tick("L1")
        vm.onReason("Other")
        vm.onToggleRestock()
        vm.onRefund()
        val sent = source.sent.single().first
        assertEquals(true, sent.getBoolean("restock"))
    }

    @Test fun aRefundNeedsAnItemAndAReason() {
        val source = FakeRefundSource()
        val vm = refund(source)
        vm.find()
        vm.onRefund()
        assertEquals(RefundProblem.NoLines, vm.ui.problem)
        vm.tick("L1")
        vm.onRefund()
        assertEquals(RefundProblem.ReasonRequired, vm.ui.problem)
        assertTrue(source.sent.isEmpty())
        vm.onReason("Damaged")
        assertNull(vm.ui.problem)
    }

    @Test fun aRefundOverTheLimitShowsTheEnginesMessage() {
        val source = FakeRefundSource()
        source.outcomes += RefundOutcome.Refused("Needs owner approval (coming soon)")
        val vm = refund(source)
        vm.find()
        vm.tick("L1")
        vm.onReason("Damaged")
        vm.onRefund()
        assertEquals(RefundProblem.Refused("Needs owner approval (coming soon)"), vm.ui.problem)
        assertEquals(false, vm.ui.busy)
        assertNull(vm.ui.refunded)
    }

    @Test fun offlineNeitherFindsNorRefunds() {
        val source = FakeRefundSource().also { it.unreachable = true }
        val vm = refund(source)
        vm.find()
        assertEquals(RefundLookup.Unavailable, vm.ui.lookup)
        assertEquals(TillConnection.Offline, vm.ui.connection)
        source.unreachable = false
        source.outcomes += RefundOutcome.NeedsConnection
        vm.find()
        vm.tick("L1")
        vm.onReason("Damaged")
        vm.onRefund()
        assertEquals(RefundProblem.Offline, vm.ui.problem)
        assertEquals(TillConnection.Offline, vm.ui.connection)
    }

    @Test fun aRetryKeepsTheKeyUntilTheRefundIsDone() {
        val source = FakeRefundSource()
        source.outcomes += RefundOutcome.NeedsConnection
        source.outcomes += RefundOutcome.NotFinished
        val vm = refund(source)
        vm.find()
        vm.tick("L1")
        vm.onReason("Damaged")
        repeat(3) { vm.onRefund() }
        val keys = source.sent.map { it.second }
        assertEquals(1, keys.toSet().size)
        assertEquals(3, source.sent.size)
        assertEquals(Money(330), vm.ui.refunded)
        assertEquals(RefundLookup.Idle, vm.ui.lookup)
        vm.find()
        vm.tick("L1")
        vm.onReason("Damaged")
        vm.onRefund()
        assertNotEquals(source.sent[0].second, source.sent[3].second)
    }

    @Test fun aChangedChoiceTakesANewKey() {
        val source = FakeRefundSource().also { it.outcomes += RefundOutcome.NotFinished }
        val vm = refund(source)
        vm.find()
        vm.tick("L1")
        vm.onReason("Damaged")
        vm.onRefund()
        vm.onReason("Other")
        vm.onRefund()
        assertNotEquals(source.sent[0].second, source.sent[1].second)
        assertTrue(source.sent.all { it.first.has("items") && it.first.getJSONArray("items").length() == 1 })
    }
}
