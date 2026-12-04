package com.kora.mobile.feature.till

import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.contracts.decodeApplicationCatalog
import com.kora.mobile.domain.till.CashierApprovals
import com.kora.mobile.domain.till.ContractProblem
import com.kora.mobile.domain.till.OwnerApprovals
import com.kora.mobile.domain.till.TillContract
import com.kora.mobile.domain.till.TillContractResolver
import com.kora.mobile.domain.till.TillContractResult
import org.json.JSONArray
import org.json.JSONObject

/**
 * Everything the pos pack publishes for the till in one catalogue (the close-till catalogue plus the pay-out
 * approval commands and queries), with the meanings the pack declares, and the changes the meaning tests make to it.
 */
object MeaningFixtures {
    private fun text(path: String) =
        MeaningFixtures::class.java.classLoader!!
            .getResourceAsStream(path)!!
            .use { it.readBytes().toString(Charsets.UTF_8) }

    fun manifest() = JSONObject(text("till/register-manifest.json"))

    /** The whole till catalogue as the Engine publishes it to an owner. */
    fun full(): JSONObject {
        val base = JSONObject(text("till/close-till-catalog.json"))
        val added = JSONObject(text("till/payout-approval-catalog.json"))
        val queries = base.getJSONArray("published_queries")
        val known = objects(queries).map { it.getString("name") }.toSet()
        val operations = base.getJSONArray("published_operations")
        objects(added.getJSONArray("published_operations")).forEach(operations::put)
        objects(added.getJSONArray("published_queries")).filter { it.getString("name") !in known }.forEach(queries::put)
        val schemas = base.getJSONArray("schemas")
        val have = objects(schemas).map { it.schemaId() }.toSet()
        objects(added.getJSONArray("schemas")).filter { it.schemaId() !in have }.forEach(schemas::put)
        return base
    }

    private fun JSONObject.schemaId(): String = getJSONObject("ref").getString("id")

    fun decode(json: JSONObject): EngineApplicationCatalog =
        EngineContractDecoder
            .fromAssets(ApplicationProvider.getApplicationContext())
            .decodeApplicationCatalog(json.toString())

    fun objects(array: JSONArray): List<JSONObject> = (0 until array.length()).map { array.getJSONObject(it) }

    private fun JSONObject.items(): List<JSONObject> =
        objects(getJSONArray("published_operations")) + objects(getJSONArray("published_queries"))

    private fun JSONObject.nameOf(): String =
        optString("operation_ref").substringAfterLast('~').ifEmpty { getString("name") }

    /** The operation or query called [name]. */
    fun JSONObject.item(name: String): JSONObject = items().first { it.nameOf() == name }

    fun JSONObject.presentation(name: String): JSONObject = item(name).getJSONObject("presentation")

    /** A second operation or query beside [name], with the same presentation and so the same meanings. */
    fun JSONObject.duplicate(name: String): JSONObject {
        val original = item(name)
        val copy = JSONObject(original.toString())
        val key = if (original.has("operation_ref")) "published_operations" else "published_queries"
        if (original.has("operation_ref")) {
            copy.put("operation_ref", original.getString("operation_ref") + "_copy")
        } else {
            copy.put("name", name + "_copy")
        }
        getJSONArray(key).put(copy)
        return this
    }

    fun JSONObject.without(vararg names: String): JSONObject {
        for (key in listOf("published_operations", "published_queries")) {
            val kept = objects(getJSONArray(key)).filter { it.nameOf() !in names }
            put(key, JSONArray(kept))
        }
        return this
    }

    /** The same catalogue as a shop whose pack declared no meaning at all. */
    fun JSONObject.withoutMeanings(): JSONObject {
        items().forEach {
            it.getJSONObject("presentation").remove("meaning")
            it.getJSONObject("presentation").remove("value_meanings")
        }
        return this
    }

    /** The catalogue and page with every operation and query renamed and the meant enum values lettered. */
    class Neutral(
        val catalog: JSONObject,
        val manifest: JSONObject,
        val operations: Map<String, String>,
        val queries: Map<String, String>,
    )

    /**
     * Renames every operation to `op_N` and every query to `q_N`, and replaces the input values that carry a
     * published meaning by letters in the opposite order of the original list, so that no name, no order and no
     * literal word of the pack is left to read.
     */
    fun neutral(json: JSONObject = full()): Neutral {
        val operations = mutableMapOf<String, String>()
        val queries = mutableMapOf<String, String>()
        objects(json.getJSONArray("published_operations")).forEachIndexed { i, op ->
            val old = op.getString("operation_ref")
            val renamed = "${op.getString("owner_module_id")}~area~op_$i"
            operations[old] = renamed
            op.put("operation_ref", renamed).put("capability", "area").put("operation", "op_$i")
            letterTheValues(json, op)
        }
        objects(json.getJSONArray("published_queries")).forEachIndexed { i, query ->
            queries[query.getString("name")] = "q_$i"
            query.put("name", "q_$i").put("route", "/q/$i").put("capability", "area")
        }
        val page = manifest()
        val renamedText =
            operations.entries.fold(page.toString()) { acc, (old, new) -> acc.replace("\"$old\"", "\"$new\"") }
        val renamedPage = JSONObject(renamedText)
        objects(renamedPage.getJSONObject("spec").getJSONArray("resources")).forEach { resource ->
            val params = resource.getJSONObject("params")
            queries[params.getString("query_name")]?.let { params.put("query_name", it) }
        }
        return Neutral(json, renamedPage, operations, queries)
    }

    private fun letterTheValues(
        json: JSONObject,
        operation: JSONObject,
    ) {
        val meant = operation.getJSONObject("presentation").optJSONObject("value_meanings") ?: return
        val id = operation.getJSONObject("input_schema").getString("id")
        val schema = objects(json.getJSONArray("schemas")).first { it.schemaId() == id }
        for (path in meant.keys().asSequence().toList()) {
            val values = meant.getJSONObject(path)
            val byToken = values.keys().asSequence().associateBy { values.getString(it) }
            val letters =
                byToken.keys
                    .sortedDescending()
                    .withIndex()
                    .associate { (i, token) -> byToken.getValue(token) to ('A' + i).toString() }
            val properties = schema.getJSONObject("schema").getJSONObject("properties")
            val parts = path.split('.')
            val top = properties.getJSONObject(parts[0])
            val entry = top.optJSONObject("items")?.getJSONObject("properties")
            val node = if (parts.size == 1) top else entry!!.getJSONObject(parts[1])
            node.put("enum", JSONArray(letters.values.sorted()))
            val renamed = JSONObject()
            letters.forEach { (old, letter) -> renamed.put(letter, values.getString(old)) }
            meant.put(path, renamed)
        }
    }

    /** What the till and its approvals found, as the references and names they carry. */
    data class Features(
        val payIn: String? = null,
        val payOut: String? = null,
        val ask: String? = null,
        val cancel: String? = null,
        val approve: String? = null,
        val decline: String? = null,
        val methods: String? = null,
        val refunds: String? = null,
        val keep: String? = null,
        val void: String? = null,
        val sale: String? = null,
        val open: String? = null,
        val close: String? = null,
    )

    class Found(
        val features: Features,
        val contract: TillContract,
        val skipped: List<ContractProblem>,
    )

    fun find(
        catalog: JSONObject,
        manifest: JSONObject = manifest(),
    ): Found {
        val decoded = decode(catalog)
        val resolved = TillContractResolver.resolve(manifest, decoded) as? TillContractResult.Resolved
        checkNotNull(resolved) { "unresolved" }
        val contract = resolved.contract
        val ops = contract.operations
        val cashier = CashierApprovals.resolve(decoded, contract)
        val owner = OwnerApprovals.resolve(decoded)
        val held = ops.close?.held
        val features =
            Features(
                payIn = ops.payIn?.operation?.ref,
                payOut = ops.payOut?.operation?.ref,
                ask = cashier?.ask?.operation?.ref,
                cancel = cashier?.cancel?.ref,
                approve = owner?.approve?.ref,
                decline = owner?.decline?.ref,
                methods = contract.shift.methods?.name,
                refunds = contract.shift.refunds?.name,
                keep = held?.keep,
                void = held?.void,
                sale = ops.recordSale?.ref,
                open = ops.open?.operation?.ref,
                close = ops.close?.operation?.ref,
            )
        return Found(features, contract, resolved.skipped)
    }
}
