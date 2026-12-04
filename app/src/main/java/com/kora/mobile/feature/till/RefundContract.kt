package com.kora.mobile.feature.till

import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EnginePublishedQuery
import com.kora.mobile.core.contracts.EngineSchemaRef
import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.data.QueueResult
import com.kora.mobile.data.TillRepository
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.OperationRef
import com.kora.mobile.domain.till.QueryRef
import com.kora.mobile.domain.till.TillContract
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/** The sale the cashier asked for: its row, what is left of each line and how it was paid. */
sealed interface SaleLookup {
    data class Found(
        val sale: JSONObject,
        val lines: List<JSONObject>,
        val payments: List<JSONObject>,
    ) : SaleLookup

    data object NotFound : SaleLookup

    /** The Engine could not be reached or does not publish the query. */
    data object Unavailable : SaleLookup
}

/** What came of sending the refund. */
sealed interface RefundOutcome {
    /** The Engine has it, or (when the operation may wait) it is saved and [sent] says whether it went out. */
    data class Done(
        val sent: Boolean,
    ) : RefundOutcome

    /** The Engine said no; [message] is its own words. */
    data class Refused(
        val message: String?,
    ) : RefundOutcome

    data object NeedsConnection : RefundOutcome

    /** Not confirmed: repeat the same call under the same key. */
    data object NotFinished : RefundOutcome
}

/** What the refund page reads and writes. */
interface RefundSource {
    suspend fun find(receipt: String): SaleLookup

    suspend fun send(
        input: JSONObject,
        key: String,
    ): RefundOutcome
}

/**
 * The refund's queries and operation, found by the fields each publishes and the inputs each takes, never by name.
 * [resolve] is null when any part is missing, so the till hides the feature.
 */
@Suppress("LongParameterList")
class RefundContract private constructor(
    val lookup: QueryRef,
    val receiptInput: String,
    val lines: QueryRef,
    val payments: QueryRef,
    val operation: OperationRef,
    val offlineEligible: Boolean,
    val reasons: List<String>,
    val cashMethod: String,
    val itemInputs: Set<String>,
    val paymentInputs: Set<String>,
    /** Input name to the session row field that fills it, for the lookup and the operation alike. */
    val context: Map<String, String>,
) {
    companion object {
        @Suppress("ReturnCount")
        fun resolve(
            catalog: EngineApplicationCatalog,
            contract: TillContract,
        ): RefundContract? {
            val operation = contract.operations.returnSale
            val published = operation?.let { op -> catalog.operations.firstOrNull { it.operationRef == op.ref } }
            if (operation == null || published == null) return null
            val reasons = operation.inputs[REASON]?.options.orEmpty()
            val itemProps = entryProperties(catalog, published.inputSchema, ITEMS)
            val payProps = entryProperties(catalog, published.inputSchema, PAYMENTS)
            val cash = payProps.optJSONObject(METHOD)?.let(::methods)?.firstOrNull(::isCash)
            val module = contract.session.ownerModuleId
            val owned = catalog.queries.filter { it.ownerModuleId == module }.map { ref(catalog, it) }
            val context = contract.saleContext
            val lookup =
                owned
                    .filter { it.hasFields(LOOKUP_FIELDS) && it.inputs.any { n -> n in context } }
                    .singleOrNull { q -> q.inputs.count { it !in context } == 1 }
            val lines = owned.filter { it.hasFields(LINE_FIELDS) && it.keyedBySale(context) }.singleOrNull()
            val payments = owned.filter { it.hasFields(PAYMENT_FIELDS) && it.keyedBySale(context) }.singleOrNull()
            val takes = listOf(ITEMS, PAYMENTS, REASON, RETURN_AGAINST).all { it in operation.inputs }
            val usable = takes && reasons.isNotEmpty() && cash != null
            if (lookup == null || lines == null || payments == null) return null
            if (!usable) return null
            return RefundContract(
                lookup = lookup,
                receiptInput = lookup.inputs.first { it !in context },
                lines = lines,
                payments = payments,
                operation = operation,
                offlineEligible = published.offlineEligible,
                reasons = reasons,
                cashMethod = cash,
                itemInputs = itemProps.keys().asSequence().toSet(),
                paymentInputs = payProps.keys().asSequence().toSet(),
                context = context,
            )
        }

        private fun QueryRef.hasFields(fields: List<String>) = fields.all { it in this.fields }

        private fun QueryRef.keyedBySale(context: Map<String, String>) = inputs.size == 1 && inputs[0] !in context

        private fun ref(
            catalog: EngineApplicationCatalog,
            query: EnginePublishedQuery,
        ) = QueryRef(
            query.ownerModuleId,
            query.name,
            query.allowedFields,
            schema(catalog, query.inputSchema)?.let(::inputNames).orEmpty(),
            query.pageLimit,
        )

        private fun inputNames(schema: JSONObject): List<String> {
            val names = schema.optJSONObject(PROPERTIES)?.keys() ?: return emptyList()
            return names.asSequence().toList()
        }

        private fun schema(
            catalog: EngineApplicationCatalog,
            ref: EngineSchemaRef,
        ) = catalog.schemas.firstOrNull { it.ref == ref }?.schema

        private fun entryProperties(
            catalog: EngineApplicationCatalog,
            ref: EngineSchemaRef,
            input: String,
        ): JSONObject =
            schema(catalog, ref)
                ?.optJSONObject(PROPERTIES)
                ?.optJSONObject(input)
                ?.optJSONObject("items")
                ?.optJSONObject(PROPERTIES) ?: JSONObject()

        private fun methods(property: JSONObject): List<String> =
            property.optJSONArray("enum")?.let { list -> (0 until list.length()).map { list.getString(it) } }.orEmpty()

        private fun isCash(method: String) = method.equals(CASH, ignoreCase = true)
    }
}

private const val PROPERTIES = "properties"
private const val ITEMS = "items"
private const val PAYMENTS = "payments"
private const val REASON = "reason"
private const val RETURN_AGAINST = "return_against"
private const val METHOD = "method"
private const val CASH = "cash"
private val LOOKUP_FIELDS = listOf("name", "register", "total", "status", "till_session")
private val LINE_FIELDS = listOf("item", "unit_price", "sold_quantity", "remaining_quantity")
private val PAYMENT_FIELDS = listOf("name", "method", "amount")

/** [RefundSource] over the till repository: queries are read online; the refund is run, or saved when it may wait. */
class RepositoryRefundSource(
    private val repository: TillRepository,
    private val scope: Scope,
    private val catalog: EngineApplicationCatalog,
    private val refund: RefundContract,
    private val session: JSONObject,
) : RefundSource {
    override suspend fun find(receipt: String): SaleLookup =
        try {
            val input = JSONObject().put(refund.receiptInput, receipt)
            refund.lookup.inputs.forEach { name -> context(name)?.let { input.put(name, it) } }
            val rows = repository.page(scope, catalog, refund.lookup, input)?.rows
            val head = rows?.firstOrNull()
            when {
                rows == null -> SaleLookup.Unavailable
                head == null -> SaleLookup.NotFound
                else -> {
                    val sale = JSONObject().put(refund.lines.inputs.single(), head.optString("name"))
                    val lines = repository.page(scope, catalog, refund.lines, sale)?.rows
                    val paid = JSONObject().put(refund.payments.inputs.single(), head.optString("name"))
                    val payments = repository.page(scope, catalog, refund.payments, paid)?.rows
                    if (lines == null || payments == null) {
                        SaleLookup.Unavailable
                    } else {
                        SaleLookup.Found(head, lines, payments)
                    }
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: KoraError) {
            SaleLookup.Unavailable
        }

    private fun context(name: String): Any? =
        refund.context[name]?.takeUnless { session.isNull(it) }?.let { session.get(it) }

    override suspend fun send(
        input: JSONObject,
        key: String,
    ): RefundOutcome =
        if (refund.offlineEligible) {
            saved(input, key)
        } else {
            when (val result = repository.execute(scope, catalog, refund.operation, input, key)) {
                is ExecuteResult.Completed -> RefundOutcome.Done(sent = true)
                ExecuteResult.NotFinished -> RefundOutcome.NotFinished
                ExecuteResult.NeedsConnection -> RefundOutcome.NeedsConnection
                is ExecuteResult.Refused -> RefundOutcome.Refused(result.error.message)
                ExecuteResult.NotPublished -> RefundOutcome.Refused(null)
            }
        }

    private suspend fun saved(
        input: JSONObject,
        key: String,
    ): RefundOutcome =
        try {
            when (repository.queue(scope, catalog, refund.operation, input, key)) {
                QueueResult.Rejected -> RefundOutcome.Refused(null)
                else -> RefundOutcome.Done(sent = syncSent())
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: KoraError) {
            RefundOutcome.NotFinished
        }

    private suspend fun syncSent() = runCatching { repository.sync(scope, catalog).error == null }.getOrDefault(false)
}
