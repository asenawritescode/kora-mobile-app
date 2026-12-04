package com.kora.mobile.feature.till

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RefundContractTest {
    private fun resolve(
        vararg without: String,
        offlineEligible: Boolean = false,
    ): RefundContract? {
        val catalog = RefundFixtures.catalog(*without, offlineEligible = offlineEligible)
        return RefundContract.resolve(catalog, RefundFixtures.contract(catalog))
    }

    @Test fun aShopThatPublishesTheRefundGetsItsContractByShape() {
        val refund = resolve()!!
        assertEquals("refund_lookup", refund.lookup.name)
        assertEquals("receipt", refund.receiptInput)
        assertEquals("sale_lines", refund.lines.name)
        assertEquals("sale_payments", refund.payments.name)
        assertEquals(listOf("Damaged", "Wrong item", "Changed their mind", "Other"), refund.reasons)
        assertEquals("Cash", refund.cashMethod)
        assertFalse(refund.offlineEligible)
    }

    @Test fun theContractSaysWhenTheOperationMayWait() {
        assertTrue(resolve(offlineEligible = true)!!.offlineEligible)
    }

    @Test fun eachMissingPartHidesTheFeature() {
        listOf("return_sale", "refund_lookup", "sale_lines", "sale_payments").forEach { missing ->
            assertNull(missing, resolve(missing))
        }
        assertNotNull(resolve())
    }
}
