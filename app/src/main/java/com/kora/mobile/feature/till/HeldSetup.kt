package com.kora.mobile.feature.till

/**
 * The till setup being shown, and a newer one the Engine published that waits for the sale in hand to end. A changed
 * till is never swapped in while a sale has lines (that would rebuild the screen and lose the cart); a refusal or any
 * other non-ready answer replaces what is shown at once.
 */
internal data class HeldSetup(
    val shown: TillSetup,
    val waiting: TillSetup.Ready? = null,
) {
    /** What the setup flow just emitted; [busy] is true while a sale has lines. */
    fun offer(
        next: TillSetup,
        busy: Boolean,
    ): HeldSetup =
        if (busy && next is TillSetup.Ready && shown is TillSetup.Ready) {
            copy(waiting = next)
        } else {
            HeldSetup(next)
        }

    /** Applies the waiting setup once no sale is in hand. */
    fun settle(busy: Boolean): HeldSetup = if (!busy && waiting != null) HeldSetup(waiting) else this
}
