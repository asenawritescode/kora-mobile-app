package com.kora.mobile.domain.till

import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EnginePublishedOperation
import com.kora.mobile.core.contracts.EnginePublishedQuery
import com.kora.mobile.core.contracts.EngineSchemaRef
import org.json.JSONArray
import org.json.JSONObject

private const val AMOUNT = "amount"
private const val REASON = "reason"
private const val NOTE = "note"

/** What the cashier can do about a pay-out over the limit: ask, cancel the ask, and read the answer. */
data class CashierApprovals(
    val ask: CashMovement,
    val cancel: OperationRef?,
    val requests: QueryRef,
) {
    /** The input of [cancel] that names the request, or null when cancelling is not published. */
    val cancelField: String? get() = cancel?.inputs?.keys?.singleOrNull()

    companion object {
        /**
         * Found from the till's contract: [ask] has the shape of the till's pay-out; [requests] is the query of the
         * till's module that carries a decision (status, who decided, the decision note) and is keyed like the
         * till's queries. Null when any of the two is missing, so the till offers no asking.
         */
        fun resolve(
            catalog: EngineApplicationCatalog,
            contract: TillContract,
        ): CashierApprovals? {
            val payOut = contract.operations.payOut ?: return null
            val module = contract.session.ownerModuleId
            val operations = catalog.operations.filter { it.ownerModuleId == module }.map { catalog.operationRef(it) }
            val ask =
                byMeaning(operations, TillMeaning.REQUEST, OperationRef::meaning)
                    .singleOrNull()
                    ?.takeIf { it.takesCash(payOut.sessionField) }
                    ?.let { CashMovement(it, payOut.sessionField, it.inputs[AMOUNT]?.type, reasonsOf(it)) }
            val requests =
                catalog.queries
                    .filter { it.ownerModuleId == module && DECISION_FIELDS.all(it.allowedFields::contains) }
                    .map { catalog.queryRef(it) }
                    .filter { query -> query.inputs.isNotEmpty() && query.inputs.all { it in contract.saleContext } }
                    .singleOrNull()
            if (ask == null || requests == null) return null
            val cancel =
                byMeaning(operations, TillMeaning.CANCEL, OperationRef::meaning)
                    .singleOrNull()
                    ?.takeIf { it.inputs.size == 1 }
            return CashierApprovals(ask, cancel, requests)
        }

        private fun reasonsOf(operation: OperationRef) = operation.inputs[REASON]?.options.orEmpty()

        private fun OperationRef.takesCash(sessionField: String): Boolean =
            inputs.keys.all { it in setOf(sessionField, AMOUNT, REASON, NOTE) } &&
                listOf(sessionField, AMOUNT, REASON).all { it in inputs } &&
                reasonsOf(this).isNotEmpty()
    }
}

/** What an owner or manager sees and does: the waiting requests, approve, and decline with an optional note. */
data class OwnerApprovals(
    val waiting: QueryRef,
    val approve: OperationRef,
    val decline: OperationRef?,
) {
    /** The input of [approve] that names the request. */
    val movementField: String get() = approve.inputs.keys.single()

    companion object {
        /**
         * The waiting list is the one published query that carries a pay-out's amount, reason, cashier, register and
         * till but no decision. Approve and decline are operations of its module: approve takes only the request,
         * decline the request and a note. Null unless both the list and approve are published to this user.
         */
        fun resolve(catalog: EngineApplicationCatalog): OwnerApprovals? {
            val waiting =
                catalog.queries
                    .filter { query ->
                        WAITING_FIELDS.all(query.allowedFields::contains) &&
                            DECISION_FIELDS.none(query.allowedFields::contains)
                    }.singleOrNull() ?: return null
            val operations =
                catalog.operations.filter { it.ownerModuleId == waiting.ownerModuleId }.map { catalog.operationRef(it) }
            val approve =
                byMeaning(operations, TillMeaning.APPROVE, OperationRef::meaning)
                    .singleOrNull()
                    ?.takeIf { it.inputs.size == 1 }
            if (approve == null) return null
            val movement = approve.inputs.keys.single()
            val decline =
                byMeaning(operations, TillMeaning.DECLINE, OperationRef::meaning)
                    .singleOrNull()
                    ?.takeIf { it.inputs.keys == setOf(movement, NOTE) }
            return OwnerApprovals(catalog.queryRef(waiting), approve, decline)
        }
    }
}

private val DECISION_FIELDS = listOf("status", "decided_by", "decision_note")
private val WAITING_FIELDS = listOf("name", AMOUNT, REASON, "cashier", "register", "till_session", "creation")

private fun EngineApplicationCatalog.schemaProperties(ref: EngineSchemaRef): JSONObject =
    schemas.firstOrNull { it.ref == ref }?.schema?.optJSONObject("properties") ?: JSONObject()

private fun EngineApplicationCatalog.queryRef(query: EnginePublishedQuery) =
    QueryRef(
        query.ownerModuleId,
        query.name,
        query.allowedFields,
        schemaProperties(query.inputSchema).keys().asSequence().toList(),
        query.pageLimit,
        query.presentation.publishedMeaning(),
    )

private fun EngineApplicationCatalog.operationRef(operation: EnginePublishedOperation): OperationRef {
    val properties = schemaProperties(operation.inputSchema)
    val inputs =
        properties.keys().asSequence().associateWith { name ->
            val property = properties.optJSONObject(name)
            InputSpec(
                property?.optString("type")?.takeIf(String::isNotEmpty),
                property?.optJSONArray("enum").strings(),
            )
        }
    return OperationRef(
        operation.operationRef,
        operation.ownerModuleId,
        inputs,
        operation.presentation.publishedMeaning(),
        operation.presentation.publishedValueMeanings(),
    )
}

private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf(String::isNotEmpty) }
