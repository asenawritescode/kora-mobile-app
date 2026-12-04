package com.kora.mobile.domain.till

import com.kora.mobile.domain.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class CartTotalTest(
    private val name: String,
    private val cart: Cart,
    private val expectedMinor: Long,
) {
    @Test
    fun totalsInMinorUnits() {
        assertEquals(name, Money(expectedMinor), cart.total)
    }

    companion object {
        private val bread = Money(12_550)
        private val milk = Money(6_000)

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any?>> =
            listOf(
                arrayOf("empty cart is zero", Cart(), 0L),
                arrayOf("one line", Cart().add("bread", bread), 12_550L),
                arrayOf("quantity multiplies the price", Cart().add("bread", bread, 3), 37_650L),
                arrayOf(
                    "lines add up",
                    Cart().add("bread", bread, 2).add("milk", milk),
                    31_100L,
                ),
                arrayOf(
                    "adding the same item adds to its quantity",
                    Cart().add("milk", milk).add("milk", milk, 2),
                    18_000L,
                ),
                arrayOf(
                    "setting a quantity replaces it",
                    Cart().add("milk", milk, 5).setQuantity("milk", 1),
                    6_000L,
                ),
                arrayOf(
                    "removing a line drops its amount",
                    Cart().add("bread", bread).add("milk", milk).remove("bread"),
                    6_000L,
                ),
            )
    }
}

class CartTest {
    private val bread = Money(12_550)

    @Test
    fun addKeepsInsertionOrderAndExistingPrice() {
        val cart =
            Cart()
                .add("bread", bread)
                .add("milk", Money(6_000))
                .add("bread", Money(99_999))

        assertEquals(listOf("bread", "milk"), cart.lines.map { it.itemKey })
        assertEquals(Money(12_550), cart.lines.first().unitPrice)
        assertEquals(2, cart.lines.first().quantity)
    }

    @Test
    fun originalCartIsUnchanged() {
        val before = Cart().add("bread", bread)
        before.add("milk", Money(6_000)).setQuantity("bread", 4)

        assertEquals(1, before.lines.size)
        assertEquals(1, before.lines.first().quantity)
    }

    @Test
    fun rejectsQuantityBelowOne() {
        assertThrows(IllegalArgumentException::class.java) { Cart().add("bread", bread, 0) }
        assertThrows(IllegalArgumentException::class.java) { Cart().add("bread", bread).setQuantity("bread", 0) }
    }

    @Test
    fun removingAnUnknownItemChangesNothing() {
        val cart = Cart().add("bread", bread)

        assertEquals(cart, cart.remove("missing"))
    }
}

@RunWith(Parameterized::class)
class CashBalanceTest(
    private val name: String,
    private val total: Long,
    private val given: Long,
    private val expected: CashBalance,
) {
    @Test
    fun givesChangeOrShortAmount() {
        assertEquals(name, expected, cashBalance(Money(total), Money(given)))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any?>> =
            listOf(
                arrayOf("exact cash gives no change", 10_000L, 10_000L, CashBalance.Change(Money(0))),
                arrayOf("more cash gives change", 10_000L, 12_050L, CashBalance.Change(Money(2_050))),
                arrayOf("less cash is short", 10_000L, 7_500L, CashBalance.Short(Money(2_500))),
            )
    }
}
