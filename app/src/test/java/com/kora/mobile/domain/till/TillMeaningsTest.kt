package com.kora.mobile.domain.till

import com.kora.mobile.domain.TabKind
import com.kora.mobile.feature.till.MeaningFixtures
import com.kora.mobile.feature.till.MeaningFixtures.Features
import com.kora.mobile.feature.till.MeaningFixtures.duplicate
import com.kora.mobile.feature.till.MeaningFixtures.presentation
import com.kora.mobile.feature.till.MeaningFixtures.without
import com.kora.mobile.feature.till.MeaningFixtures.withoutMeanings
import com.kora.mobile.frame.MenuFixtures
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Same-shaped operations and queries are told apart by the meaning the pack declared, never by a name. */
@RunWith(RobolectricTestRunner::class)
class TillMeaningsTest {
    private val drawer = "pos.core~pos.drawer~"
    private val full =
        Features(
            payIn = "${drawer}record_pay_in",
            payOut = "${drawer}record_pay_out",
            ask = "${drawer}request_pay_out",
            cancel = "${drawer}cancel_pay_out_request",
            approve = "${drawer}approve_pay_out",
            decline = "${drawer}decline_pay_out",
            methods = "payments_by_method",
            refunds = "refunds_by_method",
            keep = "Keep",
            void = "Void",
            sale = "pos.core~pos.checkout~record_sale",
            open = "${drawer}open_session",
            close = "${drawer}close_session",
        )

    private val selling = Features(sale = full.sale, open = full.open, close = full.close)

    @Test
    fun everyFeatureResolvesFromItsMeaning() {
        assertEquals(full, MeaningFixtures.find(MeaningFixtures.full()).features)
    }

    @Test
    fun renamingEveryNameAndValueChangesNothingButTheNames() {
        val neutral = MeaningFixtures.neutral()
        val found = MeaningFixtures.find(neutral.catalog, neutral.manifest).features
        val expected =
            full.copy(
                payIn = neutral.operations.getValue(full.payIn!!),
                payOut = neutral.operations.getValue(full.payOut!!),
                ask = neutral.operations.getValue(full.ask!!),
                cancel = neutral.operations.getValue(full.cancel!!),
                approve = neutral.operations.getValue(full.approve!!),
                decline = neutral.operations.getValue(full.decline!!),
                methods = neutral.queries.getValue(full.methods!!),
                refunds = neutral.queries.getValue(full.refunds!!),
                keep = "B",
                void = "A",
                sale = neutral.operations.getValue(full.sale!!),
                open = neutral.operations.getValue(full.open!!),
                close = neutral.operations.getValue(full.close!!),
            )
        assertEquals(expected, found)
    }

    @Test
    fun withRealNamesButNoMeaningsEveryMeaningFeatureIsAbsentAndSellingStays() {
        val found = MeaningFixtures.find(MeaningFixtures.full().withoutMeanings())
        assertEquals(selling, found.features)
        assertTrue(found.skipped.none { it.role == ContractRole.Close || it.role == ContractRole.Open })
    }

    private class Duplicate(
        val name: String,
        val role: ContractRole?,
        val hides: (Features) -> Features,
    )

    @Test
    fun aMeaningOnTwoItemsHidesThatFeatureAndRecordsTheProblem() {
        val cases =
            listOf(
                Duplicate("record_pay_in", ContractRole.PayIn) { it.copy(payIn = null) },
                Duplicate("record_pay_out", ContractRole.PayOut) { it.copy(payOut = null, ask = null, cancel = null) },
                Duplicate("payments_by_method", ContractRole.PaymentTotals) { it.copy(methods = null) },
                Duplicate("refunds_by_method", ContractRole.RefundTotals) { it.copy(refunds = null) },
                Duplicate("request_pay_out", null) { it.copy(ask = null, cancel = null) },
                Duplicate("cancel_pay_out_request", null) { it.copy(cancel = null) },
                Duplicate("approve_pay_out", null) { it.copy(approve = null, decline = null) },
                Duplicate("decline_pay_out", null) { it.copy(decline = null) },
            )
        for (case in cases) {
            val found = MeaningFixtures.find(MeaningFixtures.full().duplicate(case.name))
            assertEquals(case.name, case.hides(full), found.features)
            if (case.role != null) assertTrue(case.name, found.skipped.any { it.role == case.role })
        }
    }

    private fun heldValues(json: JSONObject): JSONObject =
        json.presentation("close_session").getJSONObject("value_meanings").getJSONObject("held.action")

    @Test
    fun twoValuesWithTheSameMeaningHideTheKeepAndVoidStep() {
        val json = MeaningFixtures.full()
        heldValues(json).put("Other", "keep")
        val found = MeaningFixtures.find(json)
        val close = found.contract.operations.close
        assertEquals(full.copy(keep = null, void = null), found.features)
        assertNull(close?.held)
    }

    @Test
    fun aValueMeaningWithoutItsPairHidesTheKeepAndVoidStep() {
        val json = MeaningFixtures.full()
        heldValues(json).remove("Void")
        assertEquals(full.copy(keep = null, void = null), MeaningFixtures.find(json).features)
    }

    private fun movePresentation(
        json: JSONObject,
        from: String,
        to: String,
    ): JSONObject {
        val meaning = json.presentation(from).remove("meaning")
        json.presentation(to).put("meaning", meaning)
        return json
    }

    // Cancelling and the owner's approvals are only offered together with asking, and approving with its list.
    private val noApprovals = full.copy(ask = null, cancel = null, approve = null, decline = null)

    @Test
    fun theRightMeaningOnTheWrongShapeIsRefused() {
        val cases =
            listOf(
                Triple("record_pay_in", "void_sale", full.copy(payIn = null)),
                Triple("approve_pay_out", "void_sale", full.copy(approve = null, decline = null)),
                Triple("refunds_by_method", "payments_by_account", full.copy(refunds = null)),
                Triple("payments_by_method", "payments_by_account", full.copy(methods = null)),
                Triple("request_pay_out", "approve_pay_out", noApprovals),
            )
        for ((from, to, expected) in cases) {
            val found = MeaningFixtures.find(movePresentation(MeaningFixtures.full(), from, to))
            assertEquals("$from on $to", expected, found.features)
        }
    }

    private fun sharedOnly(vararg keep: String): JSONObject {
        val json = MeaningFixtures.full().without("record_pay_in", "record_pay_out")
        val meanings = json.presentation("record_cash_movement").getJSONObject("value_meanings")
        val values = meanings.getJSONObject("direction")
        for (key in values.keys().asSequence().toList()) if (values.getString(key) !in keep) values.remove(key)
        return json
    }

    @Test
    fun theSharedOperationServesADirectionOnlyWhenItPublishedThatValue() {
        val sharedRef = "${drawer}record_cash_movement"
        val cases =
            mapOf(
                listOf("in", "out") to (sharedRef to sharedRef),
                listOf("in") to (sharedRef to null),
                listOf("out") to (null to sharedRef),
                emptyList<String>() to (null to null),
            )
        for ((published, expected) in cases) {
            val found = MeaningFixtures.find(sharedOnly(*published.toTypedArray())).features
            assertEquals("$published in", expected.first, found.payIn)
            assertEquals("$published out", expected.second, found.payOut)
        }
    }

    @Test
    fun theSharedOperationServesOnlyTheDirectionThatHasNoOperationOfItsOwn() {
        val json = MeaningFixtures.full().without("record_pay_in")
        val found = MeaningFixtures.find(json).features
        assertEquals("${drawer}record_cash_movement", found.payIn)
        assertEquals(full.payOut, found.payOut)
    }

    @Test
    fun theSharedOperationOnTwoItemsHidesBothDirections() {
        val json = sharedOnly("in", "out").duplicate("record_cash_movement")
        val found = MeaningFixtures.find(json)
        assertNull(found.features.payIn)
        assertNull(found.features.payOut)
        assertTrue(found.skipped.any { it.role == ContractRole.PayIn })
    }

    @Test
    fun theDirectionValueSentIsThePublishedOne() {
        val neutral = MeaningFixtures.neutral(sharedOnly("in", "out"))
        val contract = MeaningFixtures.find(neutral.catalog, neutral.manifest).contract
        val movement = contract.operations.payIn!!
        assertEquals("B", movement.directionValue(Direction.In))
        assertEquals("A", movement.directionValue(Direction.Out))
    }

    @Test
    fun withEveryMeaningAbsentSellingOpeningAndClosingStillResolve() {
        val ops = MeaningFixtures.find(MeaningFixtures.full().withoutMeanings()).contract.operations
        assertEquals(full.sale, ops.recordSale?.ref)
        assertEquals(full.open, ops.open?.operation?.ref)
        assertEquals(full.close, ops.close?.operation?.ref)
        assertNull(ops.close?.held)
        assertEquals("closing_count", ops.close?.countField)
    }

    @Test
    fun aShopWithoutATillHasNoTillAndNothingBreaks() {
        val frame = MenuFixtures.frame("many_modules")
        assertTrue(frame.tabs.none { it.kind == TabKind.Register })
        val notATill = MeaningFixtures.manifest()
        notATill.getJSONObject("spec").getJSONObject("layout").put("type", "single")
        val result = TillContractResolver.resolve(notATill, MeaningFixtures.decode(MeaningFixtures.full()))
        assertEquals(TillContractResult.Unresolved(listOf(ContractProblem.NotRegisterLayout)), result)
    }
}
