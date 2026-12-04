package com.kora.mobile.feature.till

import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.contracts.decodeApplicationCatalog
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.till.TillContract
import com.kora.mobile.domain.till.TillContractResolver
import com.kora.mobile.domain.till.TillContractResult
import org.json.JSONArray
import org.json.JSONObject
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** The till fixtures (which already publish the three sale queries the refund reads), with options for the tests. */
internal object RefundFixtures {
    val currency = Currency("KES", 0)

    /** Wed 18 Nov 2026, 12:30 UTC. */
    val clock: Clock = Clock.fixed(Instant.parse("2026-11-18T12:30:00Z"), ZoneOffset.UTC)

    val session: JSONObject =
        JSONObject(mapOf("name" to "TS-1", "register" to "REG-1", "location" to "Main", "shift" to "SH-1"))

    private fun text(path: String) =
        RefundFixtures::class.java.classLoader!!
            .getResourceAsStream(path)!!
            .use { it.readBytes().toString(Charsets.UTF_8) }

    /** A shop whose catalogue lacks the operations or queries named in [without]. */
    fun catalog(
        vararg without: String,
        offlineEligible: Boolean = false,
    ): EngineApplicationCatalog {
        val catalog = JSONObject(text("till/application-catalog.json"))
        val queries = objects(catalog.getJSONArray("published_queries"))
        catalog.put("published_queries", JSONArray(queries.filter { it.getString("name") !in without }))
        val operations = objects(catalog.getJSONArray("published_operations"))
        val kept = operations.filter { op -> without.none { op.getString("operation_ref").endsWith("~$it") } }
        kept.filter { it.getString("operation_ref").endsWith("~return_sale") }.forEach {
            it.put("offline_eligible", offlineEligible)
        }
        catalog.put("published_operations", JSONArray(kept))
        return EngineContractDecoder
            .fromAssets(ApplicationProvider.getApplicationContext())
            .decodeApplicationCatalog(catalog.toString())
    }

    private fun objects(array: JSONArray) = (0 until array.length()).map { array.getJSONObject(it) }

    fun contract(catalog: EngineApplicationCatalog): TillContract {
        val result = TillContractResolver.resolve(JSONObject(text("till/register-manifest.json")), catalog)
        return (result as? TillContractResult.Resolved ?: error("unresolved: $result")).contract
    }

    fun refund(catalog: EngineApplicationCatalog = catalog()): RefundContract =
        RefundContract.resolve(catalog, contract(catalog)) ?: error("no refund contract")

    fun head(
        number: String = "S-0427",
        withOwnerName: Boolean = true,
    ): JSONObject =
        JSONObject()
            .put("name", number)
            .put("register", "REG-1")
            .put("customer", "Grace Wanjiku")
            .put("total", "910")
            .put("status", "Paid")
            .put("creation", "2026-11-18T11:52:00Z")
            .put("owner", "joseph@shop.test")
            .put("till_session", "TS-1")
            .also { if (withOwnerName) it.put("owner_name", "Joseph K.") }

    private fun line(
        id: String,
        item: String,
        price: Int,
        sold: Int,
        remaining: Int,
    ) = JSONObject()
        .put("name", id)
        .put("item", item)
        .put("unit_price", price)
        .put("sold_quantity", sold)
        .put("remaining_quantity", remaining)

    fun saleLines(): List<JSONObject> =
        listOf(
            line("L1", "Cooking oil 1 L", 330, 1, 1),
            line("L2", "Unga 2 kg", 230, 2, 2),
            line("L3", "Bar soap", 120, 1, 1),
        )

    fun cashPayment(): List<JSONObject> =
        listOf(JSONObject().put("name", "P1").put("method", "Cash").put("amount", 910))

    fun found(
        withOwnerName: Boolean = true,
        lines: List<JSONObject> = saleLines(),
    ) = SaleLookup.Found(head(withOwnerName = withOwnerName), lines, cashPayment())
}

/** A refund source with set answers that records what it was asked and what was sent. */
internal class FakeRefundSource(
    private val sales: Map<String, SaleLookup> = mapOf("S-0427" to RefundFixtures.found()),
) : RefundSource {
    val finds = mutableListOf<String>()
    val sent = mutableListOf<Pair<JSONObject, String>>()
    var unreachable = false
    val outcomes = ArrayDeque<RefundOutcome>()

    override suspend fun find(receipt: String): SaleLookup {
        finds += receipt
        return if (unreachable) SaleLookup.Unavailable else sales[receipt] ?: SaleLookup.NotFound
    }

    override suspend fun send(
        input: JSONObject,
        key: String,
    ): RefundOutcome {
        sent += input to key
        return outcomes.removeFirstOrNull() ?: RefundOutcome.Done(sent = true)
    }
}
