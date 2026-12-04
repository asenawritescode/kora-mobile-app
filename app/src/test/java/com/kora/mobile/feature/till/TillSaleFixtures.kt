package com.kora.mobile.feature.till

import com.kora.mobile.data.NumberSupply
import com.kora.mobile.data.SaleNumber
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.till.CartLine

/** The sale lines of the WS-Till boards, in the board's currency. */
internal object TillSaleFixtures {
    val currency = Currency("KES", 0)

    private fun line(
        key: String,
        name: String,
        price: Long,
        quantity: Int,
        stock: Int?,
    ) = SaleLineView(CartLine(key, Money(price), quantity), name, stock)

    val cartLines =
        listOf(
            line("unga", "Unga 2 kg", 230, 2, 48),
            line("oil", "Cooking oil 1 L", 330, 1, 22),
            line("milk", "Milk 500 ml", 65, 3, 40),
        )

    val stockErrorLines =
        listOf(
            line("unga", "Unga 2 kg", 230, 1, 48),
            line("sugar", "Sugar 1 kg", 170, 7, 6),
        )

    fun sheet(
        lines: List<SaleLineView> = cartLines,
        number: SaleNumber? = SaleNumber.Assigned("S-0430"),
        supply: NumberSupply? = null,
    ) = SaleSheetState(lines, currency, number, supply)

    fun noActions() = SaleSheetActions({}, {}, { _, _ -> }, {}, {})
}
