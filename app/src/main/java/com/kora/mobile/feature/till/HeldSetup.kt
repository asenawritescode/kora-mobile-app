package com.kora.mobile.feature.till

/**
 * The till setup being shown, and a newer one the Engine published that waits for the sale in hand to end. A changed
 * till is never swapped in while the till is busy (a sale has lines, a save is running, or the Pay and Done screens
 * are up): that would rebuild the screen, lose the cart or the receipt, and cancel the save. A refusal or any other
 * non-ready answer replaces what is shown at once.
 */
internal data class HeldSetup(
    val shown: TillSetup,
    val waiting: TillSetup.Ready? = null,
) {
    /** What the setup flow just emitted; [busy] is true unless the till is idle. */
    fun offer(
        next: TillSetup,
        busy: Boolean,
    ): HeldSetup =
        if (busy && next is TillSetup.Ready && shown is TillSetup.Ready) {
            copy(waiting = next)
        } else {
            HeldSetup(next)
        }

    /** Applies the waiting setup once the till is idle. */
    fun settle(busy: Boolean): HeldSetup = if (!busy && waiting != null) HeldSetup(waiting) else this
}
