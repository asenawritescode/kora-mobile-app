package com.kora.mobile.feature.till

import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money

/** Where the sale is: picking items, reviewing the lines, taking cash, or paid. */
enum class SaleStep { Items, Review, Pay, Done }

/** Why the sale could not be saved. The cashier keeps the sale and may try again. */
enum class SaleProblem { CannotSave, NotAccepted, NeedsConnection }

/** One-line notices the screen shows as a toast, once. */
sealed interface TillMessage {
    /** The open sale was held. */
    data object Held : TillMessage

    /** The Engine refused a write; [text] is its own words. */
    data class Refused(
        val text: String,
    ) : TillMessage
}

/** The paid sale: its number, the total and the change to give. */
data class PaidSale(
    val number: String,
    val total: Money,
    val change: Money,
)

/** Everything the till screen draws. */
data class TillUiState(
    val currency: Currency,
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    val connection: TillConnection = TillConnection.Online,
    val finder: FinderState,
    val sale: SaleSheetState,
    val step: SaleStep = SaleStep.Items,
    val cashGiven: String = "",
    val busy: Boolean = false,
    val problem: SaleProblem? = null,
    val paid: PaidSale? = null,
    val holdOffered: Boolean = true,
    val message: TillMessage? = null,
) {
    /**
     * True when nothing is in hand: no lines, no save running, and neither the Pay nor the Done screen up. Only then
     * may a changed till setup replace this screen.
     */
    val idle: Boolean get() = sale.lines.isEmpty() && !busy && step != SaleStep.Pay && step != SaleStep.Done
}

/** What the cashier can do on the till. */
data class TillActions(
    val finder: FinderActions,
    val onReview: () -> Unit,
    val onCloseSheet: () -> Unit,
    val onHold: () -> Unit,
    val onSetQuantity: (itemKey: String, quantity: Int) -> Unit,
    val onRemove: (itemKey: String) -> Unit,
    val onTakePayment: () -> Unit,
    val onCashGiven: (String) -> Unit,
    val onTakeCash: () -> Unit,
    val onNewSale: () -> Unit,
    val onRetry: () -> Unit,
    val onMessageShown: () -> Unit,
    val onBack: () -> Unit,
    /** Opens the till menu; null hides the ⋯ button (no row would be in it). */
    val onMenu: (() -> Unit)? = null,
    val onOpenHeld: () -> Unit = {},
)
