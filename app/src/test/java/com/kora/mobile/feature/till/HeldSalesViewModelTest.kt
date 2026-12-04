package com.kora.mobile.feature.till

import com.kora.mobile.data.SaleNumber
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.till.QueryRef
import com.kora.mobile.domain.till.SaleInputs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneOffset

/** A held list as the Engine answers it, with the writes it was asked for. */
internal class FakeHeld(
    var rows: List<JSONObject>,
    val lines: Map<String, List<JSONObject>>,
) : HeldDesk {
    var fromCache = false
    var deleteResult: SaveResult = SaveResult.Saved(sent = true)
    val deleted = mutableListOf<String>()

    override suspend fun held() = HeldLoad(rows, fromCache)

    override suspend fun lines(sale: String) = lines[sale]

    override suspend fun delete(
        sale: String,
        key: String,
    ): SaveResult {
        deleted += sale
        return deleteResult
    }
}

internal object HeldRowsFixture {
    fun row(
        name: String,
        at: String,
        total: String,
        held: String? = null,
    ) = JSONObject()
        .put("name", name)
        .put("held_at", at)
        .put("held_by", "Joseph K.")
        .put("held_name", held ?: JSONObject.NULL)
        .put("total", total)

    fun line(
        item: String,
        quantity: Int,
    ) = JSONObject().put("item", item).put("quantity", quantity).put("unit_price", "1")

    val first = row("S-0425", "2026-11-18 07:55:00", "460")
    val second = row("S-0427", "2026-11-18T10:12:00Z", "330", held = "Mama Wambui, back after the bank")

    val lines =
        mapOf(
            "S-0425" to listOf(line("unga", 2)),
            "S-0427" to listOf(line("oil", 1)),
        )
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HeldSalesViewModelTest {
    private val contract = TillFixtures.contract()
    private val kes = Currency("KES", 0)
    private val session =
        JSONObject(mapOf("name" to "TS-1", "register" to "REG-1", "location" to "Main", "shift" to "SH-1"))
    private val limitText = "20 held sales is the most for one till. Recall or delete one first."

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private class Shop(
        val till: TillViewModel,
        val tillDesk: FakeDesk,
        val held: HeldSalesViewModel,
        val heldDesk: FakeHeld,
    )

    private fun shop(
        rows: List<JSONObject> = listOf(HeldRowsFixture.first, HeldRowsFixture.second),
        tillDesk: FakeDesk = FakeDesk(),
    ): Shop {
        val inputs = SaleInputs(TillFixtures.catalog(), contract.operations.recordSale, contract.saleContext)
        val parts =
            TillParts(
                currency = kes,
                session = session,
                inputs = inputs,
                recordSale = contract.operations.recordSale,
                holdSale = contract.operations.holdSale,
                bindings = contract.finderBindings,
                locationField = contract.saleContext["location"],
                cashier = "Joseph K.",
            )
        val till = TillViewModel(tillDesk, FakeNumbers(), parts, TillFixtures.clock, ZoneOffset.UTC)
        val heldDesk = FakeHeld(rows, HeldRowsFixture.lines)
        return Shop(till, tillDesk, HeldSalesViewModel(heldDesk, till, kes, 20, ZoneOffset.UTC), heldDesk)
    }

    private fun Shop.add(
        key: String,
        quantity: Int = 1,
    ) {
        val favourites = till.state.value.finder.favourites
        till.onAdd(favourites.first { it.key == key }, quantity)
    }

    private val Shop.heldSales get() = held.state.value.sales

    private val Shop.heldNames get() = heldSales.map { it.sale }

    private val Shop.paid get() = till.state.value.paid

    private val Shop.change get() = paid?.change

    private val Shop.holdInput get() = tillDesk.single().second

    private val Shop.sale get() = till.state.value.sale

    @Test fun theListShowsEachHeldSaleWithItsTimeNameAndItems() {
        val shop = shop()
        val (first, second) = shop.held.state.value.sales
        assertEquals("S-0425", first.sale)
        assertEquals("07:55 AM", first.title)
        assertEquals("07:55", first.heldAt)
        assertEquals("Joseph K.", first.heldBy)
        assertEquals(Money(460), first.total)
        assertEquals("2 × Unga", first.summary)
        assertEquals("Mama Wambui, back after the bank", second.title)
        assertEquals("1 × Cooking oil", second.summary)
        assertEquals(2, shop.held.state.value.count)
        assertEquals(20, shop.held.state.value.limit)
    }

    @Test fun theListQueryIsAskedWithEveryInputItPublishesFromTheSession() {
        val inputs = SaleInputs(TillFixtures.catalog(), contract.operations.recordSale, contract.saleContext)

        fun query(vararg names: String) = QueryRef("pos.core", "held_sales", emptyList(), names.toList(), 20)
        val both = inputs.heldQuery(query("register", "till_session"), session)
        assertEquals("REG-1", both.getString("register"))
        assertEquals("TS-1", both.getString("till_session"))
        val before = inputs.heldQuery(query("till_session"), session)
        assertEquals(listOf("till_session"), before.keys().asSequence().toList())
        val after = inputs.heldQuery(query("register"), session)
        assertEquals(listOf("register"), after.keys().asSequence().toList())
    }

    @Test fun anEmptyListIsEmptyNotAFailure() {
        val shop = shop(rows = emptyList())
        shop.held.onOpen()
        val state = shop.held.state.value
        assertTrue(state.sales.isEmpty())
        assertFalse(state.loading)
        assertNull(state.problem)
    }

    @Test fun recallingIntoAnEmptySaleOpensItUnderItsOwnNumber() {
        val shop = shop()
        shop.held.onOpen()
        shop.held.onRecall("S-0425")
        assertEquals(SaleNumber.Assigned("S-0425"), shop.sale.number)
        assertEquals(listOf("unga" to 2), shop.sale.lines.map { it.line.itemKey to it.line.quantity })
        assertEquals(Money(460), shop.sale.total)
        assertTrue(shop.tillDesk.saved.isEmpty())
        val state = shop.held.state.value
        assertFalse(state.open)
        assertEquals(HeldMessage.Recalled("07:55 AM", null, emptyList()), state.message)
    }

    @Test fun recallingOverAnOpenSaleHoldsThatSaleFirst() {
        val shop = shop()
        shop.add("oil")
        shop.held.onRecall("S-0425")
        val (kind, input) = shop.tillDesk.single()
        assertEquals(SaleWrite.Hold, kind)
        assertEquals("S-0430", input.getString("sale_number"))
        assertEquals("Swapped at 07:58", input.getString("held_name"))
        assertEquals("Joseph K.", input.getString("held_by"))
        assertEquals(SaleNumber.Assigned("S-0425"), shop.sale.number)
        assertEquals(HeldMessage.Recalled("07:55 AM", "S-0430", emptyList()), shop.held.state.value.message)
    }

    @Test fun aRecalledSaleLeavesTheListWhileItIsOpen() {
        val shop = shop()
        shop.held.onRecall("S-0425")
        assertEquals(listOf("S-0427"), shop.heldNames)
    }

    @Test fun payingARecalledSaleSendsItsOwnNumberSoItGoesFromHeldToPaid() {
        val shop = shop()
        shop.held.onRecall("S-0425")
        shop.till.onReview()
        shop.till.onTakePayment()
        shop.till.onCashGiven("500")
        shop.till.onTakeCash()
        val (kind, input) = shop.tillDesk.single()
        assertEquals(SaleWrite.Sale, kind)
        assertEquals("S-0425", input.getString("sale_number"))
        assertEquals("unga", input.getJSONArray("items").getJSONObject(0).getString("item"))
        assertEquals(Money(40), shop.change)
        assertEquals(SaleStep.Done, shop.till.state.value.step)
    }

    @Test fun holdingARecalledSaleAgainKeepsItsNumber() {
        val shop = shop()
        shop.held.onRecall("S-0425")
        shop.till.onHold()
        assertEquals("S-0425", shop.holdInput.getString("sale_number"))
    }

    @Test fun recallWarnsAboutShortStock() {
        val shop = shop(rows = listOf(HeldRowsFixture.row("S-0431", "2026-11-18 08:00:00", "1190")))
        val sugar = listOf(HeldRowsFixture.line("sugar", 7))
        val desk = FakeHeld(shop.heldDesk.rows, mapOf("S-0431" to sugar))
        val held = HeldSalesViewModel(desk, shop.till, kes, 20, ZoneOffset.UTC)
        held.onRecall("S-0431")
        assertEquals(HeldMessage.Recalled("08:00 AM", null, listOf("Sugar")), held.state.value.message)
    }

    @Test fun anItemThatIsNoLongerSoldStopsTheRecall() {
        val shop = shop(rows = listOf(HeldRowsFixture.row("S-0432", "2026-11-18 08:00:00", "50")))
        val gone = mapOf("S-0432" to listOf(HeldRowsFixture.line("bread", 1)))
        val held = HeldSalesViewModel(FakeHeld(shop.heldDesk.rows, gone), shop.till, kes, 20, ZoneOffset.UTC)
        held.onRecall("S-0432")
        assertEquals(HeldProblem.ItemsGone(listOf("bread")), held.state.value.problem)
        assertTrue(shop.sale.lines.isEmpty())
    }

    @Test fun deletingRemovesTheSaleAndSaysSo() {
        val shop = shop()
        shop.held.onDelete("S-0425")
        assertEquals(listOf("S-0425"), shop.heldDesk.deleted)
        assertEquals(listOf("S-0427"), shop.heldNames)
        assertEquals(HeldMessage.Deleted("S-0425"), shop.held.state.value.message)
        shop.held.onMessageShown()
        assertNull(shop.held.state.value.message)
    }

    @Test fun aRefusedDeleteKeepsTheSaleAndShowsTheEngineText() {
        val shop = shop()
        shop.heldDesk.deleteResult = SaveResult.Refused("Only a held sale of this till can be deleted")
        shop.held.onDelete("S-0425")
        val state = shop.held.state.value
        assertEquals(2, state.count)
        assertEquals(HeldProblem.Refused("Only a held sale of this till can be deleted"), state.problem)
        assertFalse(state.busy)
    }

    @Test fun deletingOfflineNeedsAConnectionWhenTheEngineAllowsNoQueue() {
        val shop = shop()
        shop.heldDesk.deleteResult = SaveResult.NeedsConnection
        shop.held.onDelete("S-0425")
        assertEquals(HeldProblem.NeedsConnection, shop.held.state.value.problem)
        assertEquals(2, shop.held.state.value.count)
    }

    @Test fun theLimitRefusalFromTheEngineIsShownAndTheSaleIsKept() {
        val desk = FakeDesk().apply { next = SaveResult.Refused(limitText) }
        val shop = shop(tillDesk = desk)
        shop.add("unga", 2)
        shop.till.onHold()
        val state = shop.till.state.value
        assertEquals(TillMessage.Refused(limitText), state.message)
        assertEquals(1, shop.sale.lines.size)
        assertFalse(state.busy)
        assertEquals(SaleNumber.Assigned("S-0430"), shop.sale.number)
    }

    @Test fun aRecallThatCannotHoldTheOpenSaleChangesNothing() {
        val desk = FakeDesk().apply { next = SaveResult.Refused(limitText) }
        val shop = shop(tillDesk = desk)
        shop.add("oil")
        shop.held.onRecall("S-0425")
        assertEquals(HeldProblem.Refused(limitText), shop.held.state.value.problem)
        assertEquals(SaleNumber.Assigned("S-0430"), shop.sale.number)
        assertEquals(listOf("oil"), shop.sale.lines.map { it.line.itemKey })
    }

    @Test fun offlineTheListComesFromTheSavedCopyAndRecallStillWorks() {
        val desk = FakeDesk().apply { online = false }
        val shop = shop(tillDesk = desk)
        shop.heldDesk.fromCache = true
        shop.held.onOpen()
        assertTrue(shop.held.state.value.offline)
        shop.add("oil")
        shop.held.onRecall("S-0425")
        val (kind, _) = desk.single()
        assertEquals(SaleWrite.Hold, kind)
        assertEquals(SaleNumber.Assigned("S-0425"), shop.sale.number)
    }

    @Test fun holdingOfflineIsSavedOnTheDeviceAndMarkedOffline() {
        val desk = FakeDesk().apply { online = false }
        val shop = shop(tillDesk = desk)
        shop.add("unga")
        shop.till.onHold()
        assertEquals(TillConnection.Offline, shop.till.state.value.connection)
        assertEquals(TillMessage.Held, shop.till.state.value.message)
        assertEquals(1, desk.saved.size)
    }

    @Test fun aHoldThatNeedsTheEngineAsksForAConnection() {
        val desk = FakeDesk().apply { next = SaveResult.NeedsConnection }
        val shop = shop(tillDesk = desk)
        shop.add("unga")
        shop.till.onHold()
        assertEquals(SaleProblem.NeedsConnection, shop.till.state.value.problem)
        assertEquals(1, shop.sale.lines.size)
    }
}
