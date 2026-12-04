package com.kora.mobile.feature.till

import com.kora.mobile.domain.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A changed till never replaces the one in hand while the cart has lines; a refusal always does. */
@RunWith(RobolectricTestRunner::class)
class TillSetupHoldTest {
    private val current = TillSetup.Ready(TillFixtures.catalog(), TillFixtures.contract(), Currency("KES", 0))
    private val changed = current.copy(catalog = current.catalog.copy(revision = current.catalog.revision + 1))
    private val newest = current.copy(catalog = current.catalog.copy(revision = current.catalog.revision + 2))

    @Test
    fun aChangedTillWaitsWhileTheCartHasLines() {
        val held = HeldSetup(current).offer(changed, busy = true)

        assertSame(current, held.shown)
        assertSame(changed, held.waiting)
    }

    @Test
    fun theWaitingTillIsAppliedWhenTheCartEmpties() {
        val held = HeldSetup(current).offer(changed, busy = true)

        assertSame("still busy: nothing changes", held, held.settle(busy = true))
        val after = held.settle(busy = false)
        assertSame(changed, after.shown)
        assertNull(after.waiting)
    }

    @Test
    fun aNewerChangeReplacesTheOneWaiting() {
        val held = HeldSetup(current).offer(changed, busy = true).offer(newest, busy = true)

        assertSame(current, held.shown)
        assertSame(newest, held.waiting)
    }

    @Test
    fun withAnEmptyCartAChangeIsAppliedAtOnce() {
        val held = HeldSetup(current).offer(changed, busy = false)

        assertSame(changed, held.shown)
        assertNull(held.waiting)
    }

    @Test
    fun aRefusalReplacesTheTillEvenWithLinesInTheCart() {
        val refused = TillSetup.Failed("catalog 403")
        val held = HeldSetup(current).offer(changed, busy = true).offer(refused, busy = true)

        assertEquals(refused, held.shown)
        assertNull(held.waiting)
    }

    @Test
    fun theFirstSetupIsShownEvenIfASaleIsSomehowOpen() {
        val held = HeldSetup(TillSetup.Loading).offer(current, busy = true)

        assertSame(current, held.shown)
    }
}
