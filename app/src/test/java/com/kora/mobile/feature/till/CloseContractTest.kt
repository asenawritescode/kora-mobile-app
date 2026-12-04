package com.kora.mobile.feature.till

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The close operation and the report queries are found by shape in the Engine pack's catalogue. */
@RunWith(RobolectricTestRunner::class)
class CloseContractTest {
    @Test fun theCloseOperationFindsItsHeldListByShape() {
        val close = CloseFixtures.contract().operations.close!!
        assertEquals("closing_count", close.countField)
        assertEquals(listOf("shift"), close.sessionFields)
        val held = close.held!!
        assertEquals("held", held.field)
        assertEquals("sale", held.saleField)
        assertEquals("action", held.actionField)
        assertEquals("Keep", held.keep)
        assertEquals("Void", held.void)
        val inputs = listOf("difference_reason", "difference_note", "left_in_drawer", "closing_counts")
        assertEquals(inputs, close.difference.keys.toList())
    }

    @Test fun anOlderCloseWithoutAHeldListStillResolves() {
        val close = TillFixtures.contract().operations.close!!
        assertNull(close.held)
        assertEquals("closing_count", close.countField)
    }

    @Test fun everyReportQueryIsFoundAndThePaymentQueriesAreToldApartByTheirName() {
        val shift = CloseFixtures.contract().shift
        assertEquals("x_report_session", shift.header?.name)
        assertEquals("z_report", shift.closed?.name)
        assertEquals("z_report_sales", shift.sales?.name)
        assertEquals("z_report_payouts", shift.payouts?.name)
        assertEquals("payments_by_method", shift.methods?.name)
        assertEquals("refunds_by_method", shift.refunds?.name)
    }

    @Test fun aCashierShopLacksTheOwnerQueriesAndStillResolves() {
        val contract = CloseFixtures.contract(*CloseFixtures.cashierHidden)
        assertNull(contract.shift.sales)
        assertNull(contract.shift.payouts)
        assertNull(contract.shift.methods)
        assertNull(contract.shift.refunds)
        assertNotNull(contract.shift.closed)
        assertNotNull(contract.shiftSummary)
        assertNotNull(contract.operations.close)
    }

    @Test fun aShopWithNoReportQueriesHasNoReportAndNoMenuRow() {
        val none = arrayOf("x_report", "expected_cash", "z_report", "x_report_session") + CloseFixtures.cashierHidden
        val contract = CloseFixtures.contract(*none)
        assertNull(contract.shift.closed)
        assertNull(contract.shift.header)
        val rows = tillMenuItems(contract, false, TillMenuItem.entries.toSet())
        assertEquals(listOf(TillMenuItem.Refund, TillMenuItem.Held, TillMenuItem.Waiting, TillMenuItem.Close), rows)
    }

    @Test fun aShopWithoutTheCloseOperationHidesTheCloseRow() {
        val contract = CloseFixtures.contract("close_session")
        assertNull(contract.operations.close)
        assertFalse(TillMenuItem.Close in tillMenuItems(contract, true, TillMenuItem.entries.toSet()))
    }
}
