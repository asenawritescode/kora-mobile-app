package com.kora.mobile.feature.till

import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.contracts.decodeApplicationCatalog
import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.domain.till.TillContract
import com.kora.mobile.domain.till.TillContractResolver
import com.kora.mobile.domain.till.TillContractResult
import org.json.JSONArray
import org.json.JSONObject

/**
 * The register view and the application catalogue of the Engine's till pack after the close work
 * (src/test/resources/till/close-till-catalog.json): `close_session` takes `held`, and the Z report, its sales and
 * pay-out queries and the held list read by register are published.
 */
object CloseFixtures {
    private fun text(path: String) =
        CloseFixtures::class.java.classLoader!!
            .getResourceAsStream(path)!!
            .use { it.readBytes().toString(Charsets.UTF_8) }

    /** The catalogue of a shop that lacks the operations and queries named in [without]. */
    fun catalog(vararg without: String): EngineApplicationCatalog {
        val json = JSONObject(text("till/close-till-catalog.json"))
        for (key in listOf("published_operations", "published_queries")) {
            val all = json.getJSONArray(key)
            val kept =
                (0 until all.length()).map { all.getJSONObject(it) }.filter { entry ->
                    val name = entry.optString("operation_ref").ifEmpty { entry.getString("name") }
                    without.none { name.endsWith("~$it") || name == it }
                }
            json.put(key, JSONArray(kept))
        }
        return EngineContractDecoder
            .fromAssets(ApplicationProvider.getApplicationContext())
            .decodeApplicationCatalog(json.toString())
    }

    fun contract(vararg without: String): TillContract {
        val manifest = JSONObject(text("till/register-manifest.json"))
        val result = TillContractResolver.resolve(manifest, catalog(*without))
        return (result as? TillContractResult.Resolved ?: error("unresolved: $result")).contract
    }

    /** The cashier's role sees no query granted to the owner and manager only. */
    val cashierHidden = arrayOf("z_report_sales", "z_report_payouts", "payments_by_method", "refunds_by_method")

    /** A `my_session` row. */
    val session: JSONObject =
        JSONObject(
            """{"name":"TS-0007","shift":"SHIFT-0007","register":"REG-1","location":"LOC-1",
                "cashier":"joseph@shop.test","opening_float":2000,"expected_cash":null,
                "creation":"2026-11-18 07:58:00","cashier_name":"Joseph K."}""",
        )

    /** An `expected_cash` row. */
    val expected: JSONObject =
        JSONObject(
            """{"name":"TS-0007","cashier":"joseph@shop.test","opening_float":2000,"cash_sale_count":64,
                "cash_sale_total":18450,"cash_refund_count":1,"cash_refund_total":230,"payout_count":1,
                "payout_total":500,"payin_count":0,"payin_total":0,"expected_cash":19720}""",
        )

    fun heldRow(
        name: String,
        heldName: String,
        total: Int,
    ) = JSONObject(
        """{"name":"$name","register":"REG-1","till_session":"TS-0006","total":$total,"held_name":"$heldName"}""",
    )

    val totals: List<JSONObject> =
        listOf(
            JSONObject("""{"status":"Held","owner":"joseph@shop.test","sale_count":2,"total":900}"""),
            JSONObject("""{"status":"Paid","owner":"joseph@shop.test","sale_count":64,"total":33940}"""),
            JSONObject("""{"status":"Return","owner":"joseph@shop.test","sale_count":1,"total":230}"""),
        )

    val closedRow: JSONObject =
        JSONObject(
            """{"name":"TS-0007","z_number":"Z-0112","register":"REG-1","cashier":"joseph@shop.test",
                "creation":"2026-11-18 07:58:00","closed_at":"2026-11-18 21:06:12","opening_float":2000,
                "expected_cash":19720,"closing_count":19520,"variance":-200,"difference_reason":"Wrong change given",
                "left_in_drawer":2000,"taken_out":17520,"cashier_name":"Joseph K."}""",
        )

    val methods: List<JSONObject> =
        listOf(
            JSONObject("""{"method":"Cash","payment_count":64,"total":33940}"""),
        )

    val refunds: List<JSONObject> = listOf(JSONObject("""{"method":"Cash","payment_count":1,"total":230}"""))

    val payouts: List<JSONObject> =
        listOf(JSONObject("""{"reason":"Transport","payout_count":1,"total":500}"""))

    /** Every report part the owner reads. */
    val fullReport =
        ReportRows(
            header =
                JSONObject(
                    """{"name":"TS-0007","register":"REG-1","status":"Closed","creation":"2026-11-18 07:58:00"}""",
                ),
            closed = closedRow,
            totals = totals,
            sales = JSONObject("""{"sale_count":64,"gross":33940}"""),
            payouts = payouts,
            methods = methods,
            refunds = refunds,
            expected = expected,
            counter = "Counter 1",
        )
}

/** Records what closing sent and answers with [answer]. */
class FakeClosing(
    var preview: ClosePreview =
        ClosePreview(expected = CloseFixtures.expected, salesCount = 64, counter = "Counter 1"),
    var report: ReportRows = CloseFixtures.fullReport,
    var answer: (JSONObject) -> ExecuteResult = { ExecuteResult.Completed(JSONObject()) },
) : ClosingDesk {
    val sent = mutableListOf<Pair<JSONObject, String>>()
    var reads = 0

    override suspend fun preview() = preview

    override suspend fun report(): ReportRows {
        reads++
        return report
    }

    override suspend fun close(
        body: JSONObject,
        key: String,
    ): ExecuteResult {
        sent += body to key
        return answer(body)
    }
}
