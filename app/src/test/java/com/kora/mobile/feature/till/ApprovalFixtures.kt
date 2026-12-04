package com.kora.mobile.feature.till

import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.contracts.decodeApplicationCatalog
import com.kora.mobile.domain.till.CashierApprovals
import com.kora.mobile.domain.till.Direction
import com.kora.mobile.domain.till.TillContract
import com.kora.mobile.domain.till.TillContractResolver
import com.kora.mobile.domain.till.TillContractResult
import org.json.JSONArray
import org.json.JSONObject

/**
 * The till's recorded catalogue plus the pay-out approval operations and queries of the pos pack
 * (src/test/resources/till/payout-approval-catalog.json: the pack's commands and queries as the Engine publishes
 * them). [Who] picks what the Engine publishes to that user: a cashier gets asking and cancelling, an owner or
 * manager also gets the waiting list, approve and decline.
 */
object ApprovalFixtures {
    enum class Who(
        val hidden: Set<String>,
    ) {
        /** A shop whose pack has no approval at all (the recorded catalogue as it was). */
        Nobody(
            setOf(
                "request_pay_out",
                "cancel_pay_out_request",
                "approve_pay_out",
                "decline_pay_out",
                "pay_out_requests",
                "waiting_pay_outs",
            ),
        ),
        Cashier(setOf("approve_pay_out", "decline_pay_out", "waiting_pay_outs")),
        Owner(emptySet()),
    }

    private fun text(path: String) =
        ApprovalFixtures::class.java.classLoader!!
            .getResourceAsStream(path)!!
            .use { it.readBytes().toString(Charsets.UTF_8) }

    private fun JSONObject.append(
        key: String,
        extra: JSONArray,
        keep: (JSONObject) -> Boolean,
    ) {
        val list = getJSONArray(key)
        for (i in 0 until extra.length()) if (keep(extra.getJSONObject(i))) list.put(extra.getJSONObject(i))
    }

    fun catalog(
        who: Who,
        vararg without: String,
    ): EngineApplicationCatalog {
        val base = JSONObject(text("till/application-catalog.json"))
        val added = JSONObject(text("till/payout-approval-catalog.json"))
        val hidden = who.hidden + without
        base.append("published_operations", added.getJSONArray("published_operations")) {
            it.getString("operation") !in hidden
        }
        base.append("published_queries", added.getJSONArray("published_queries")) { it.getString("name") !in hidden }
        base.append("schemas", added.getJSONArray("schemas")) { true }
        return EngineContractDecoder
            .fromAssets(ApplicationProvider.getApplicationContext())
            .decodeApplicationCatalog(base.toString())
    }

    fun contract(catalog: EngineApplicationCatalog): TillContract {
        val result = TillContractResolver.resolve(JSONObject(text("till/register-manifest.json")), catalog)
        return (result as? TillContractResult.Resolved ?: error("unresolved: $result")).contract
    }

    val session: JSONObject = JSONObject().put("name", "SESSION-1")

    /** The cash step's parts for a cashier of [catalog], reading the requests from [source]. */
    fun parts(
        catalog: EngineApplicationCatalog,
        source: RequestsSource,
    ): Pair<List<CashOption>, ApprovalParts?> {
        val contract = contract(catalog)
        val options = cashOptions(contract.operations, contract.saleContext, session)
        val approvals = CashierApprovals.resolve(catalog, contract)
        val out = options.first { it.direction == Direction.Out }
        val parts = approvals?.let { ApprovalParts(CashOption(Direction.Out, it.ask, out.session), it.cancel, source) }
        return options to parts
    }

    /** A `pay_out_requests` row. */
    fun requestRow(
        name: String,
        status: String,
        amount: String = "1500.00",
        reason: String = "Transport",
        note: String? = "Boda to collect stock",
        decisionNote: String? = null,
    ): JSONObject =
        JSONObject()
            .put("name", name)
            .put("amount", amount)
            .put("reason", reason)
            .put("note", note ?: JSONObject.NULL)
            .put("cashier", "joseph@shop.test")
            .put("status", status)
            .put("decided_by", JSONObject.NULL)
            .put("decided_at", JSONObject.NULL)
            .put("decision_note", decisionNote ?: JSONObject.NULL)
            .put("creation", "2026-11-18 07:50:00")

    /** A `waiting_pay_outs` row. */
    fun waitingRow(
        name: String,
        amount: String = "1500.00",
        reason: String = "Transport",
        cashier: String = "Joseph K.",
        register: String = "Counter 1",
        note: String? = "Boda to collect stock",
        creation: String = "2026-11-18 07:50:00",
    ): JSONObject =
        JSONObject()
            .put("name", name)
            .put("till_session", "SESSION-1")
            .put("register", register)
            .put("cashier", "joseph@shop.test")
            .put("cashier_name", cashier)
            .put("amount", amount)
            .put("reason", reason)
            .put("note", note ?: JSONObject.NULL)
            .put("creation", creation)
}

/** Answers every read with [answer]. */
class FakeRequests(
    var answer: RequestsRead = RequestsRead.Rows(emptyList()),
) : RequestsSource {
    var reads = 0

    override suspend fun read(): RequestsRead {
        reads++
        return answer
    }
}
