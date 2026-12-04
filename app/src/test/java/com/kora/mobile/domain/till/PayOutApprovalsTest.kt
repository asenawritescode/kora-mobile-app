package com.kora.mobile.domain.till

import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.feature.till.ApprovalFixtures
import com.kora.mobile.feature.till.ApprovalFixtures.Who
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The approval contract found from the pos pack's real command and query shapes, for each kind of user. */
@RunWith(RobolectricTestRunner::class)
class PayOutApprovalsTest {
    private fun cashier(who: Who = Who.Cashier): Pair<EngineApplicationCatalog, TillContract> {
        val catalog = ApprovalFixtures.catalog(who)
        return catalog to ApprovalFixtures.contract(catalog)
    }

    @Test fun aRequestOperationDoesNotHideTheDirectPayOut() {
        val (_, contract) = cashier()
        val payOut = contract.operations.payOut!!
        val payIn = contract.operations.payIn!!
        assertTrue(payOut.operation.ref.endsWith("~record_pay_out"))
        assertTrue(payIn.operation.ref.endsWith("~record_pay_in"))
    }

    @Test fun aCashierCanAskCancelAndReadAnswers() {
        val (catalog, contract) = cashier()
        val approvals = CashierApprovals.resolve(catalog, contract)!!
        val askRef = approvals.ask.operation.ref
        assertTrue(askRef.endsWith("~request_pay_out"))
        assertEquals("till_session", approvals.ask.sessionField)
        val payOut = contract.operations.payOut!!
        assertEquals(payOut.reasons, approvals.ask.reasons)
        assertTrue(approvals.cancel!!.ref.endsWith("~cancel_pay_out_request"))
        assertEquals("movement", approvals.cancelField)
        assertEquals("pay_out_requests", approvals.requests.name)
        assertEquals(listOf("till_session"), approvals.requests.inputs)
    }

    @Test fun aCashierGetsNoApprovalsList() {
        val (catalog, _) = cashier()
        assertNull(OwnerApprovals.resolve(catalog))
    }

    @Test fun anOwnerGetsTheListApproveAndDecline() {
        val (catalog, _) = cashier(Who.Owner)
        val owner = OwnerApprovals.resolve(catalog)!!
        assertEquals("waiting_pay_outs", owner.waiting.name)
        assertTrue(owner.approve.ref.endsWith("~approve_pay_out"))
        assertTrue(owner.decline!!.ref.endsWith("~decline_pay_out"))
        assertEquals("movement", owner.movementField)
    }

    @Test fun cancelIsNeverTakenForApproveEvenThoughTheyShareAShape() {
        val withCancelOnly = ApprovalFixtures.catalog(Who.Owner, "approve_pay_out")
        assertNull(OwnerApprovals.resolve(withCancelOnly))
        assertNotNull(OwnerApprovals.resolve(ApprovalFixtures.catalog(Who.Owner)))
    }

    @Test fun withoutTheWaitingListOrApproveNothingIsOffered() {
        assertNull(OwnerApprovals.resolve(ApprovalFixtures.catalog(Who.Owner, "waiting_pay_outs")))
        assertNull(OwnerApprovals.resolve(ApprovalFixtures.catalog(Who.Owner, "approve_pay_out", "decline_pay_out")))
    }

    @Test fun declineIsOptional() {
        val owner = OwnerApprovals.resolve(ApprovalFixtures.catalog(Who.Owner, "decline_pay_out"))!!
        assertNull(owner.decline)
    }

    @Test fun aShopWithoutApprovalsOffersNoneAndKeepsItsPayOut() {
        val (catalog, contract) = cashier(Who.Nobody)
        assertNull(CashierApprovals.resolve(catalog, contract))
        assertNull(OwnerApprovals.resolve(catalog))
        val payOut = contract.operations.payOut!!
        assertTrue(payOut.operation.ref.endsWith("~record_pay_out"))
    }

    @Test fun withoutTheRequestsQueryNothingIsAskedFor() {
        val catalog = ApprovalFixtures.catalog(Who.Cashier, "pay_out_requests")
        assertNull(CashierApprovals.resolve(catalog, ApprovalFixtures.contract(catalog)))
    }

    @Test fun withoutCancelAskingStillWorks() {
        val catalog = ApprovalFixtures.catalog(Who.Cashier, "cancel_pay_out_request")
        val approvals = CashierApprovals.resolve(catalog, ApprovalFixtures.contract(catalog))!!
        assertNull(approvals.cancel)
    }
}
