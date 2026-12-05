package com.kora.mobile.feature.till

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kora.mobile.data.NumberSupply
import com.kora.mobile.data.RefillResult
import com.kora.mobile.data.SaleNumber
import com.kora.mobile.data.offline.IntentDisplay
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.SaleInputs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

internal fun stockRow(
    item: String,
    quantity: String,
) = JSONObject().put("item", item).put("location", "Main").put("quantity", quantity)

/** A desk that saves under keys like the queue does: one write per key. */
internal class FakeDesk(
    val rows: Catalogue? = TillSaleRows.catalogue(),
) : TillDesk {
    val saved = LinkedHashMap<String, Pair<SaleWrite, JSONObject>>()
    val attempts = mutableListOf<String>()
    val displays = mutableListOf<IntentDisplay?>()

    fun single() = saved.values.single()

    var next: SaveResult? = null
    var online = true

    /** What the Engine answers to a stock read; null when it cannot be reached. */
    var freshStock: List<JSONObject>? = null

    /** When set, a save waits for it, so a test can tear the till down mid-save. */
    var hold: CompletableDeferred<Unit>? = null

    override suspend fun catalogue() = rows

    override suspend fun stock() = freshStock

    override suspend fun save(
        kind: SaleWrite,
        input: JSONObject,
        key: String,
        display: IntentDisplay?,
    ): SaveResult {
        attempts += key
        displays += display
        hold?.await()
        next?.let { return it.also { next = null } }
        saved.putIfAbsent(key, kind to input)
        return SaveResult.Saved(sent = online)
    }
}

internal class FakeNumbers(
    supply: NumberSupply = NumberSupply.Ready(40),
) : SaleNumbers {
    val supply = MutableStateFlow(supply)
    var current: String? = null
    var refills = 0
    var exhausted = false
    private var counter = 430L

    override fun supply(): Flow<NumberSupply> = supply

    override suspend fun ensureCurrent(): SaleNumber {
        if (exhausted) return SaleNumber.OutOfNumbers
        return SaleNumber.Assigned(current ?: "S-0$counter".also { current = it })
    }

    override suspend fun clear() {
        current = null
        counter++
    }

    override suspend fun refill(): RefillResult? {
        refills++
        return RefillResult.NotNeeded
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TillViewModelTest {
    private val contract = TillFixtures.contract()
    private val kes = Currency("KES", 0)
    private val session =
        JSONObject(mapOf("name" to "TS-1", "register" to "REG-1", "location" to "Main", "shift" to "SH-1"))

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun till(
        desk: FakeDesk = FakeDesk(),
        numbers: FakeNumbers = FakeNumbers(),
        currency: Currency = kes,
        without: Array<String> = emptyArray(),
    ): TillViewModel {
        val shop = if (without.isEmpty()) contract else TillFixtures.contract(*without)
        val inputs = SaleInputs(TillFixtures.catalog(*without), shop.operations.recordSale, shop.saleContext)
        val parts =
            TillParts(
                currency = currency,
                session = session,
                inputs = inputs,
                recordSale = shop.operations.recordSale,
                holdSale = shop.operations.holdSale,
                bindings = shop.finderBindings,
                locationField = shop.saleContext["location"],
            )
        return TillViewModel(desk, numbers, parts, TillFixtures.clock)
    }

    private val TillViewModel.ui get() = state.value
    private val TillViewModel.sale get() = state.value.sale
    private val TillViewModel.results get() = state.value.finder.results

    private fun TillViewModel.card(key: String) = ui.finder.shelf.first { it.key == key }

    private fun TillViewModel.add(
        key: String,
        quantity: Int = 1,
    ) = onAdd(card(key), quantity)

    private fun TillViewModel.reachPay(cash: String? = null) {
        onReview()
        onTakePayment()
        cash?.let(::onCashGiven)
    }

    @Test fun addingBuildsTheSaleAndTakesANumber() {
        val vm = till()
        vm.add("unga", 2)
        vm.add("oil")
        vm.add("unga")
        val sale = vm.sale
        assertEquals(listOf(3, 1), sale.lines.map { it.line.quantity })
        assertEquals(Money(3 * 230 + 330), sale.total)
        assertEquals(SaleNumber.Assigned("S-0430"), sale.number)
        assertEquals(3, vm.card("unga").inSale)
        val recent = vm.ui.finder.recent
        val keys = recent.map { it.key }
        assertEquals(listOf("oil", "unga"), keys.sorted())
    }

    @Test fun quantityChangesAndRemovingTheLastLineEndsTheSale() {
        val numbers = FakeNumbers()
        val vm = till(numbers = numbers)
        vm.add("unga")
        vm.onSetQuantity("unga", 4)
        assertEquals(Money(920), vm.sale.total)
        vm.onSetQuantity("unga", 0)
        assertTrue(vm.sale.lines.isEmpty())
        assertNull(vm.sale.number)
        assertNull(numbers.current)
    }

    @Test fun stockShortStopsPayment() {
        val vm = till()
        vm.add("sugar", 7)
        val line = vm.sale.lines.single()
        assertEquals(6, line.shortStock)
        assertFalse(vm.sale.canTakePayment)
        vm.onTakePayment()
        assertEquals(SaleStep.Items, vm.ui.step)
        vm.onSetQuantity("sugar", 6)
        assertTrue(vm.sale.canTakePayment)
    }

    @Test fun anOutOfDateStockFigureIsRefreshedWhenTheReviewOpensSoPaymentIsNotBlocked() {
        val desk = FakeDesk().apply { freshStock = listOf(stockRow("sugar", "20")) }
        val vm = till(desk)
        vm.add("sugar", 7)
        assertFalse(vm.sale.canTakePayment)
        assertNotNull(vm.sale.shortLine)
        vm.onReview()
        val line = vm.sale.lines.single()
        assertEquals(20, line.stock)
        assertNull(vm.sale.shortLine)
        assertTrue(vm.sale.canTakePayment)
        vm.onTakePayment()
        assertEquals(SaleStep.Pay, vm.ui.step)
    }

    @Test fun stockThatIsReallyShortStaysBlockedAndNamesTheReason() {
        val desk = FakeDesk().apply { freshStock = listOf(stockRow("sugar", "3")) }
        val vm = till(desk)
        vm.add("sugar", 7)
        vm.onReview()
        assertEquals(3, vm.sale.shortLine?.shortStock)
        assertFalse(vm.sale.canTakePayment)
    }

    @Test fun anUnreachableEngineLeavesTheSavedStockAsItWas() {
        val vm = till(FakeDesk())
        vm.add("sugar", 7)
        vm.onReview()
        assertEquals(6, vm.sale.shortLine?.shortStock)
    }

    @Test fun stockFoundShortOnThePayStepSendsTheSaleBackToTheReview() {
        val desk = FakeDesk()
        val vm = till(desk)
        vm.add("sugar", 5)
        vm.reachPay("1000")
        assertEquals(SaleStep.Pay, vm.ui.step)
        desk.freshStock = listOf(stockRow("sugar", "2"))
        vm.onReview()
        vm.onTakePayment()
        assertEquals(SaleStep.Review, vm.ui.step)
        assertTrue(desk.attempts.isEmpty())
    }

    @Test fun theTillIsIdleOnlyWithNothingInHandNotEvenTheDoneScreen() {
        val vm = till()
        assertTrue(vm.ui.idle)
        vm.add("oil")
        assertFalse(vm.ui.idle)
        vm.reachPay("400")
        assertFalse(vm.ui.idle)
        vm.onTakeCash()
        assertEquals(SaleStep.Done, vm.ui.step)
        assertFalse("the receipt is still on screen", vm.ui.idle)
        vm.onNewSale()
        assertTrue(vm.ui.idle)
    }

    @Test fun aSetupArrivingAfterPaymentWaitsForTheDoneScreenToBeDismissed() {
        val ready = TillSetup.Ready(TillFixtures.catalog(), TillFixtures.contract(), kes)
        val changed = ready.copy(catalog = ready.catalog.copy(revision = ready.catalog.revision + 1))
        val desk = FakeDesk()
        val vm = till(desk)
        var held = HeldSetup(ready)
        vm.add("oil")
        held = held.settle(!vm.ui.idle)
        vm.reachPay("400")
        vm.onTakeCash()
        held = held.offer(changed, busy = !vm.ui.idle)
        held = held.settle(!vm.ui.idle)
        assertSame("the receipt stays", ready, held.shown)
        assertEquals(SaleStep.Done, vm.ui.step)
        assertEquals(1, desk.saved.size)
        vm.onNewSale()
        held = held.settle(!vm.ui.idle)
        assertSame(changed, held.shown)
    }

    @Test fun aSaleBeingSavedIsNotCancelledWhenTheTillIsTornDown() {
        val desk = FakeDesk().apply { hold = CompletableDeferred() }
        val vm = till(desk)
        val store = ViewModelStore()
        val owned = ViewModelProvider(store, viewModelFactory { initializer { vm } })[TillViewModel::class.java]
        vm.add("oil")
        vm.reachPay("400")
        owned.onTakeCash()
        assertTrue(vm.ui.busy)
        assertFalse(vm.ui.idle)
        store.clear()
        desk.hold!!.complete(Unit)
        assertEquals(1, desk.saved.size)
        assertEquals(SaleStep.Done, vm.ui.step)
    }

    @Test fun holdSavesTheSaleUnderItsNumberAndFreesTheTill() {
        val desk = FakeDesk()
        val vm = till(desk)
        vm.add("unga", 2)
        vm.onHold()
        val (kind, input) = desk.single()
        assertEquals(SaleWrite.Hold, kind)
        assertEquals("S-0430", input.getString("sale_number"))
        assertEquals("TS-1", input.getString("till_session"))
        assertEquals("2026-11-18T07:58:00Z", input.getString("held_at"))
        assertTrue(vm.sale.lines.isEmpty())
        assertEquals(TillMessage.Held, vm.ui.message)
        vm.onMessageShown()
        assertNull(vm.ui.message)
    }

    @Test fun holdIsHiddenWhenTheEngineDoesNotPublishIt() {
        val vm = till(without = arrayOf("hold_sale"))
        assertFalse(vm.sale.holdOffered)
    }

    @Test fun cashSaleGivesChangeAndIsSavedOnce() {
        val desk = FakeDesk()
        val vm = till(desk)
        vm.add("unga", 2)
        vm.add("oil")
        vm.reachPay("1000")
        vm.onTakeCash()
        val state = vm.state.value
        assertEquals(SaleStep.Done, state.step)
        assertEquals(Money(210), state.paid?.change)
        assertEquals("S-0430", state.paid?.number)
        assertEquals(1, desk.saved.size)
        val input = desk.single().second
        assertEquals("S-0430", input.getString("sale_number"))
        assertEquals("KES", input.getString("currency"))
        val payment = input.getJSONArray("payments").getJSONObject(0)
        assertEquals(790, payment.getInt("amount"))
        assertEquals("Cash", payment.getString("method"))
        val lines = input.getJSONArray("items")
        assertEquals(2, lines.getJSONObject(0).getInt("quantity"))
        assertEquals("REG-1", input.getString("register"))
        assertEquals(TillConnection.Online, state.connection)
        vm.onNewSale()
        assertEquals(SaleStep.Items, vm.ui.step)
        assertTrue(vm.sale.lines.isEmpty())
    }

    @Test fun theSaleIsSavedWithItsNumberTotalAndCurrencyForTheWaitingList() {
        val desk = FakeDesk()
        val vm = till(desk)
        vm.add("unga", 2)
        vm.add("oil")
        vm.reachPay("1000")
        vm.onTakeCash()
        assertEquals(listOf<IntentDisplay?>(IntentDisplay("S-0430", 790, "KES")), desk.displays)
    }

    @Test fun shortCashCannotBeTaken() {
        val desk = FakeDesk()
        val vm = till(desk)
        vm.add("unga", 2)
        vm.reachPay("400")
        vm.onTakeCash()
        assertEquals(SaleStep.Pay, vm.ui.step)
        assertTrue(desk.attempts.isEmpty())
        vm.onCashGiven("460")
        vm.onTakeCash()
        assertEquals(Money(0), vm.ui.paid?.change)
    }

    @Test fun offlineSaleIsSavedAndMarkedOffline() {
        val desk = FakeDesk().apply { online = false }
        val vm = till(desk)
        vm.add("oil")
        vm.reachPay("500")
        vm.onTakeCash()
        assertEquals(SaleStep.Done, vm.ui.step)
        assertEquals(TillConnection.Offline, vm.ui.connection)
        assertEquals(1, desk.saved.size)
    }

    @Test fun aRetryKeepsTheKeyAndDoesNotDuplicate() =
        runTest {
            val desk = FakeDesk()
            val vm = till(desk)
            vm.add("oil")
            vm.reachPay("400")
            desk.next = SaveResult.Failed
            vm.onTakeCash()
            assertEquals(SaleProblem.CannotSave, vm.ui.problem)
            assertEquals(SaleStep.Pay, vm.ui.step)
            vm.onTakeCash()
            vm.onTakeCash()
            assertEquals(1, desk.attempts.toSet().size)
            assertEquals(1, desk.saved.size)
            assertEquals(SaleStep.Done, vm.ui.step)
        }

    @Test fun aNewSaleGetsANewKey() {
        val desk = FakeDesk()
        val vm = till(desk)
        repeat(2) {
            vm.add("oil")
            vm.reachPay("400")
            vm.onTakeCash()
            vm.onNewSale()
        }
        assertEquals(2, desk.saved.size)
    }

    @Test fun anEngineRefusalKeepsTheSaleAndSaysSo() {
        val desk = FakeDesk().apply { next = SaveResult.Rejected }
        val vm = till(desk)
        vm.add("oil")
        vm.reachPay("400")
        vm.onTakeCash()
        assertEquals(SaleProblem.NotAccepted, vm.ui.problem)
        assertEquals(1, vm.sale.lines.size)
    }

    @Test fun anEngineRefusalWithTextStaysOnThePayPanelUntilTheCashChanges() {
        val desk = FakeDesk().apply { next = SaveResult.Refused("Till is closed", "till.closed") }
        val vm = till(desk)
        vm.add("oil")
        vm.reachPay("400")
        vm.onTakeCash()
        assertEquals(SaleProblem.Refused("Till is closed"), vm.ui.problem)
        assertNull(vm.ui.message)
        assertEquals(SaleStep.Pay, vm.ui.step)
        vm.onCashGiven("450")
        assertNull(vm.ui.problem)
    }

    @Test fun aBlankEngineRefusalShowsTheNotAcceptedCopy() {
        val desk = FakeDesk().apply { next = SaveResult.Refused("") }
        val vm = till(desk)
        vm.add("oil")
        vm.reachPay("400")
        vm.onTakeCash()
        assertEquals(SaleProblem.NotAccepted, vm.ui.problem)
    }

    @Test fun editingTheCartAfterARefusalClearsItAndStartsANewKey() {
        val desk = FakeDesk().apply { next = SaveResult.Refused("Not allowed") }
        val vm = till(desk)
        vm.add("oil")
        vm.reachPay("1000")
        vm.onTakeCash()
        assertEquals(SaleProblem.Refused("Not allowed"), vm.ui.problem)
        vm.onSetQuantity("oil", 2)
        assertNull(vm.ui.problem)
        vm.onTakeCash()
        assertEquals(2, desk.attempts.toSet().size)
    }

    @Test fun runningOutOfNumbersBlocksPaymentUntilMoreArrive() {
        val numbers = FakeNumbers(NumberSupply.Exhausted).apply { exhausted = true }
        val vm = till(numbers = numbers)
        vm.add("oil")
        assertEquals(SaleNumber.OutOfNumbers, vm.sale.number)
        assertEquals(NumberSupply.Exhausted, vm.sale.supply)
        assertFalse(vm.sale.canTakePayment)
        vm.onTakePayment()
        assertEquals(SaleStep.Items, vm.ui.step)
        numbers.exhausted = false
        numbers.supply.value = NumberSupply.Ready(50)
        assertTrue(vm.sale.number is SaleNumber.Assigned)
        assertTrue(vm.sale.canTakePayment)
    }

    @Test fun numbersAreRefilledOnOpenAndWhenLow() {
        val numbers = FakeNumbers(NumberSupply.Ready(40))
        till(numbers = numbers)
        assertEquals(1, numbers.refills)
        numbers.supply.value = NumberSupply.Low(8)
        assertEquals(2, numbers.refills)
    }

    @Test fun unknownCurrencyShowsPlainNumbersAndCannotRecordTheSale() {
        val desk = FakeDesk(TillSaleRows.catalogue(decimals = 2))
        val vm = till(desk, currency = Currency.PLAIN)
        vm.add("oil")
        assertEquals("330.00", vm.sale.total.format(vm.ui.currency))
        vm.reachPay("400")
        vm.onTakeCash()
        val input = desk.single().second
        assertFalse(input.has("currency"))
    }

    @Test fun catalogueFailureIsShownNotHidden() {
        val vm = till(FakeDesk(rows = null))
        assertTrue(vm.ui.loadFailed)
    }

    @Test fun searchFindsByWordsCodeAndLocalName() {
        val vm = till()
        vm.onQueryChange("3 unga")
        assertEquals(listOf("unga"), vm.results.items.map { it.key })
        assertEquals(3, vm.ui.finder.addQuantity)
        vm.onQueryChange("6161")
        assertTrue(vm.ui.finder.results.byCode)
        vm.onQueryChange("zzz")
        assertTrue(vm.results.items.isEmpty())
    }
}

class CurrencySourceTest {
    @Test fun nullMeansPlainNumbers() =
        runTest {
            val scope = Scope("i", "https://x", "s", "u")
            assertEquals(Currency.PLAIN, CurrencySource { null }.formatting(scope))
            assertEquals(Currency("KES", 2), CurrencySource { Currency("KES", 2) }.formatting(scope))
        }
}
