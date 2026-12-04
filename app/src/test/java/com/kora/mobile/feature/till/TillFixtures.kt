package com.kora.mobile.feature.till

import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.contracts.decodeApplicationCatalog
import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.data.RowsLoad
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.till.TillContract
import com.kora.mobile.domain.till.TillContractResolver
import com.kora.mobile.domain.till.TillContractResult
import org.json.JSONArray
import org.json.JSONObject
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** The Engine's register view and application catalogue (src/test/resources/till), resolved into a contract. */
object TillFixtures {
    val currency = Currency("KES", 0)

    /** Wed 18 Nov 2026, 07:58 in the zone the formatter reads. */
    val clock: Clock = Clock.fixed(Instant.parse("2026-11-18T07:58:00Z"), ZoneOffset.UTC)

    private fun text(path: String) =
        TillFixtures::class.java.classLoader!!
            .getResourceAsStream(path)!!
            .use { it.readBytes().toString(Charsets.UTF_8) }

    /** The catalogue of a shop that lacks the operations named in [without]. */
    fun catalog(vararg without: String): EngineApplicationCatalog {
        val catalog = JSONObject(text("till/application-catalog.json"))
        val operations = catalog.getJSONArray("published_operations")
        val kept = (0 until operations.length()).map { operations.getJSONObject(it) }
        val shown = kept.filter { op -> without.none { op.getString("operation_ref").endsWith("~$it") } }
        catalog.put("published_operations", JSONArray(shown))
        return EngineContractDecoder
            .fromAssets(ApplicationProvider.getApplicationContext())
            .decodeApplicationCatalog(catalog.toString())
    }

    /** The contract of a shop whose catalogue lacks the operations named in [without]. */
    fun contract(vararg without: String): TillContract {
        val decoded = catalog(*without)
        val result = TillContractResolver.resolve(JSONObject(text("till/register-manifest.json")), decoded)
        return (result as? TillContractResult.Resolved ?: error("unresolved: $result")).contract
    }

    fun setup(
        contract: TillContract,
        cashierName: String? = "Joseph K.",
    ) = OpeningSetup(
        open = contract.operations.open,
        lastCloseInputs = contract.lastClose?.inputs.orEmpty(),
        currency = currency,
        cashierName = cashierName,
    )
}

/** A fake Engine for the gate: what each read returns and what was sent. */
class FakeOpening(
    var session: RowsLoad = RowsLoad.Loaded(emptyList(), false),
    var counters: RowsLoad? = RowsLoad.Loaded(listOf(counter("REG-1", "Counter 1")), false),
    var lastClose: RowsLoad? = RowsLoad.Loaded(emptyList(), false),
    var sendResult: (String) -> ExecuteResult = { ExecuteResult.Completed(JSONObject()) },
    /** The session the Engine shows once the open ran, or null while it still shows none. */
    var sessionAfterSync: JSONObject? = null,
) : TillOpening {
    val sent = mutableListOf<Pair<JSONObject, String>>()
    val lastCloseInputs = mutableListOf<JSONObject>()

    override suspend fun session() = session

    override suspend fun counters() = counters

    override suspend fun lastClose(input: JSONObject): RowsLoad? {
        lastCloseInputs += input
        return lastClose
    }

    override suspend fun send(
        body: JSONObject,
        key: String,
    ): ExecuteResult {
        sent += body to key
        val result = sendResult(key)
        if (result is ExecuteResult.Completed) {
            sessionAfterSync?.let { session = RowsLoad.Loaded(listOf(it), false) }
        }
        return result
    }

    companion object {
        fun counter(
            name: String,
            label: String,
        ) = JSONObject().put("name", name).put("register_name", label).put("location", "LOC-1")

        fun close(cashierName: String?) =
            JSONObject()
                .put("name", "CLOSE-1")
                .put("cashier", "joseph@shop.test")
                .put("cashier_name", cashierName ?: JSONObject.NULL)
                .put("left_in_drawer", "2000.00")
                .put("closed_at", "2026-11-17 21:04:00")
    }
}
