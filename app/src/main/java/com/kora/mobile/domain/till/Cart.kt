package com.kora.mobile.domain.till

import com.kora.mobile.domain.Money

data class CartLine(
    val itemKey: String,
    val unitPrice: Money,
    val quantity: Int,
) {
    init {
        require(quantity >= 1) { "quantity must be at least 1" }
    }

    val amount: Money get() = unitPrice * quantity
}

/** Immutable cart. Lines keep the order in which items were first added. */
data class Cart(
    val lines: List<CartLine> = emptyList(),
) {
    val total: Money get() = lines.fold(Money(0)) { sum, line -> sum + line.amount }

    /** Adds to the line for [itemKey], or starts a line at [unitPrice]. An existing line keeps its price. */
    fun add(
        itemKey: String,
        unitPrice: Money,
        quantity: Int = 1,
    ): Cart {
        require(quantity >= 1) { "quantity must be at least 1" }
        val existing = lines.firstOrNull { it.itemKey == itemKey }
        val updated =
            if (existing == null) {
                lines + CartLine(itemKey, unitPrice, quantity)
            } else {
                lines.map { if (it.itemKey == itemKey) it.copy(quantity = it.quantity + quantity) else it }
            }
        return copy(lines = updated)
    }

    fun setQuantity(
        itemKey: String,
        quantity: Int,
    ): Cart {
        require(quantity >= 1) { "quantity must be at least 1; use remove to delete a line" }
        return copy(lines = lines.map { if (it.itemKey == itemKey) it.copy(quantity = quantity) else it })
    }

    fun remove(itemKey: String): Cart = copy(lines = lines.filterNot { it.itemKey == itemKey })
}

/** Cash given against a total: change when the cash covers it, otherwise the short amount. */
sealed interface CashBalance {
    val amount: Money

    data class Change(
        override val amount: Money,
    ) : CashBalance

    data class Short(
        override val amount: Money,
    ) : CashBalance
}

fun cashBalance(
    total: Money,
    given: Money,
): CashBalance {
    val difference = given.minor - total.minor
    return if (difference >= 0) {
        CashBalance.Change(Money(difference))
    } else {
        CashBalance.Short(Money(-difference))
    }
}
