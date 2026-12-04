package com.kora.mobile.domain.till

import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EnginePublishedOperation
import com.kora.mobile.core.contracts.EnginePublishedQuery
import org.json.JSONArray
import org.json.JSONObject

/**
 * Finds the till's queries and operations from a page manifest (layout `register`) and the application catalogue.
 * Everything is found by what the manifest binds and by the fields each published item takes, never by an
 * operation's name, except where two items have the same shape and only the cash direction tells them apart.
 */
object TillContractResolver {
    fun resolve(
        manifest: JSONObject,
        catalog: EngineApplicationCatalog,
    ): TillContractResult {
        val page =
            Page.parse(manifest) ?: return TillContractResult.Unresolved(listOf(ContractProblem.NotRegisterLayout))
        return Resolution(page, catalog).run()
    }
}

private object Field {
    const val SESSION = "till_session"
    const val SALE_NUMBER = "sale_number"
    const val SALE = "sale"
    const val SHIFT = "shift"
    const val ITEMS = "items"
    const val PAYMENTS = "payments"
    const val RETURN_AGAINST = "return_against"
    const val AMOUNT = "amount"
    const val REASON = "reason"
    const val NOTE = "note"
    const val DIRECTION = "direction"
    val OPTIONAL_OPEN = listOf("opening_note", "opening_counts")
    val DIFFERENCE = listOf("difference_reason", "difference_note", "left_in_drawer", "closing_counts")
}

private const val SUBMIT_BINDING = "submit_operation_ref"
private val CASH_NON_SESSION = listOf(Field.AMOUNT, Field.REASON, Field.NOTE, Field.DIRECTION)

private data class Resource(
    val id: String,
    val owner: String,
    val queryName: String,
)

private data class Component(
    val props: JSONObject,
    val data: String?,
    val resourceBindings: Map<String, String>,
)

private class Page(
    val resources: List<Resource>,
    val components: List<Component>,
) {
    fun finder(): Component? = components.firstOrNull { "items" in it.resourceBindings }

    /** Context entries (input to "resource.field") of every component, in page order. */
    fun contexts(): List<Triple<String, String, String>> =
        components.flatMap { component ->
            val context = component.props.optJSONObject("context") ?: return@flatMap emptyList()
            context
                .keys()
                .asSequence()
                .mapNotNull { key ->
                    val parts = context.optString(key).split('.')
                    if (parts.size >= 2) Triple(key, parts[0], parts[1]) else null
                }.toList()
        }

    companion object {
        fun parse(manifest: JSONObject): Page? {
            val spec = manifest.optJSONObject("spec") ?: return null
            val layout = spec.optJSONObject("layout")?.takeIf { it.optString("type") == "register" } ?: return null
            val resources =
                objects(spec.optJSONArray("resources")).mapNotNull { item ->
                    val params = item.optJSONObject("params") ?: return@mapNotNull null
                    if (item.optString("query") != "published.query") return@mapNotNull null
                    Resource(item.optString("id"), params.optString("owner_module_id"), params.optString("query_name"))
                }
            return Page(resources, flatten(layout.optJSONArray("children")))
        }

        private fun flatten(children: JSONArray?): List<Component> =
            objects(children).flatMap { node ->
                val bindings = node.optJSONObject("resource_bindings")
                val map = bindings?.keys()?.asSequence()?.associateWith { bindings.optString(it) } ?: emptyMap()
                listOf(
                    Component(
                        node.optJSONObject("props") ?: JSONObject(),
                        node.optString("data").takeIf(String::isNotEmpty),
                        map,
                    ),
                ) +
                    flatten(node.optJSONArray("children"))
            }
    }
}

private fun objects(array: JSONArray?): List<JSONObject> =
    if (array == null) emptyList() else (0 until array.length()).mapNotNull { array.optJSONObject(it) }

private fun strings(array: JSONArray?): List<String> =
    if (array ==
        null
    ) {
        emptyList()
    } else {
        (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotEmpty) }
    }

// One resolution pass over one page; each private step reads one part of the published contract.
@Suppress("TooManyFunctions")
private class Resolution(
    private val page: Page,
    private val catalog: EngineApplicationCatalog,
) {
    private val problems = mutableListOf<ContractProblem>()

    fun run(): TillContractResult {
        val finder = page.finder()
        val items = finder?.let { query(it.resourceBindings["items"]) }
        val contexts = page.contexts()
        val sessionId = contexts.firstOrNull()?.second
        val session = sessionId?.let { query(it) }
        if (items == null) problems += ContractProblem.Missing(ContractRole.Items)
        if (session == null) problems += ContractProblem.Missing(ContractRole.Session)
        if (items == null || session == null) return TillContractResult.Unresolved(problems)
        val saleContext = contexts.filter { it.second == sessionId }.associate { it.first to it.third }
        val owner = session.ownerModuleId
        val owned = catalog.queries.filter { it.ownerModuleId == owner }

        fun pick(
            role: ContractRole,
            vararg fields: String,
        ) = shaped(role, owned, saleContext, *fields)
        val contract =
            TillContract(
                items = ref(items),
                categories = finder.resourceBindings["categories"]?.let { query(it) }?.let(::ref),
                stock = finder.resourceBindings["stock"]?.let { query(it) }?.let(::ref),
                finderBindings =
                    finder.props.optJSONObject("bindings")?.let { b ->
                        b.keys().asSequence().associateWith { b.optString(it) }
                    }
                        ?: emptyMap(),
                session = ref(session),
                registers = registers(session, sessionId),
                saleContext = saleContext,
                heldSales = pick(ContractRole.HeldSales, "held_at", "held_name"),
                saleItems = pick(ContractRole.SaleItems, "item", "quantity", "unit_price"),
                shiftSummary = pick(ContractRole.ShiftSummary, "status", "sale_count"),
                expectedCash = pick(ContractRole.ExpectedCash, "expected_cash", "payout_total", "payin_total"),
                lastClose = pick(ContractRole.LastClose, "closing_count", "left_in_drawer", "closed_at"),
                closedRows =
                    owned.filter { "variance" in it.allowedFields && "closing_count" in it.allowedFields }.map(
                        ::ref,
                    ),
                operations = operations(session, saleContext),
                shift = shiftQueries(owned, saleContext),
            )
        val (fatal, skipped) = problems.partition { it.role in ContractRole.needed }
        return if (fatal.isEmpty()) {
            TillContractResult.Resolved(contract, skipped)
        } else {
            TillContractResult.Unresolved(fatal)
        }
    }

    private fun query(resourceId: String?): EnginePublishedQuery? {
        val resource = page.resources.firstOrNull { it.id == resourceId } ?: return null
        return catalog.queries.firstOrNull { it.ownerModuleId == resource.owner && it.name == resource.queryName }
    }

    private fun ref(query: EnginePublishedQuery) =
        QueryRef(
            query.ownerModuleId,
            query.name,
            query.allowedFields,
            schemaProperties(query.inputSchema.id, query.inputSchema.version).keys().asSequence().toList(),
            query.pageLimit,
        )

    private fun <T> only(
        role: ContractRole,
        matches: List<T>,
        label: (T) -> String,
    ): T? {
        if (matches.size > 1) problems += ContractProblem.Ambiguous(role, matches.map(label))
        return matches.singleOrNull()
    }

    /**
     * The one query that carries [fields]. When several do, the ones whose every input the session context can
     * fill win (a query that asks for something the till cannot supply is not meant for it); still several is
     * a problem and the feature is hidden.
     */
    private fun shaped(
        role: ContractRole,
        owned: List<EnginePublishedQuery>,
        saleContext: Map<String, String>,
        vararg fields: String,
    ): QueryRef? {
        val matches = owned.filter { query -> fields.all { it in query.allowedFields } }
        val fillable =
            matches.filter { query ->
                schemaProperties(query.inputSchema.id, query.inputSchema.version).keys().asSequence().all {
                    it in saleContext
                }
            }
        return only(role, fillable.takeIf { matches.size > 1 && it.isNotEmpty() } ?: matches) { it.name }?.let(::ref)
    }

    /** The registers are the one query of the session's module that no component reads. */
    private fun registers(
        session: EnginePublishedQuery,
        sessionId: String?,
    ): QueryRef? {
        val read =
            page.components
                .flatMap { c ->
                    listOfNotNull(c.data?.substringBefore('.')) + c.resourceBindings.values
                }.toSet() +
                setOfNotNull(sessionId)
        val unread =
            page.resources.filter { it.id !in read && it.owner == session.ownerModuleId }.mapNotNull {
                query(
                    it.id,
                )
            }
        return only(ContractRole.Registers, unread) { it.name }?.let(::ref)
    }

    private fun schemaProperties(
        id: String,
        version: Int,
    ): JSONObject =
        catalog.schemas.firstOrNull { it.ref.id == id && it.ref.version == version }?.schema?.optJSONObject(
            "properties",
        )
            ?: JSONObject()

    private fun operationRef(operation: EnginePublishedOperation): OperationRef {
        val properties = schemaProperties(operation.inputSchema.id, operation.inputSchema.version)
        val inputs =
            properties.keys().asSequence().associateWith { name -> inputSpec(properties.optJSONObject(name)) }
        return OperationRef(operation.operationRef, operation.ownerModuleId, inputs)
    }

    private fun inputSpec(property: JSONObject?): InputSpec {
        val entry = property?.optJSONObject("items")?.optJSONObject("properties")
        return InputSpec(
            property?.optString("type")?.takeIf(String::isNotEmpty),
            strings(property?.optJSONArray("enum")),
            entry?.keys()?.asSequence()?.associateWith { inputSpec(entry.optJSONObject(it)) } ?: emptyMap(),
        )
    }

    private fun operations(
        session: EnginePublishedQuery,
        saleContext: Map<String, String>,
    ): TillOperations {
        val owned = catalog.operations.filter { it.ownerModuleId == session.ownerModuleId }.map(::operationRef)

        fun shape(
            role: ContractRole,
            test: (Set<String>) -> Boolean,
        ) = only(
            role,
            owned.filter {
                test(it.inputs.keys)
            },
        ) { it.ref }
        val submit =
            page.components.firstNotNullOfOrNull {
                it.props
                    .optJSONObject("bindings")
                    ?.optString(SUBMIT_BINDING)
                    ?.takeIf(String::isNotEmpty)
            }
        val recordSale =
            if (submit != null) {
                catalog.operations.firstOrNull { it.operationRef == submit }?.let(::operationRef)
            } else {
                shape(ContractRole.RecordSale) {
                    Field.ITEMS in it &&
                        Field.PAYMENTS in it &&
                        Field.SESSION in it &&
                        Field.RETURN_AGAINST !in it
                }
            }
        if (recordSale == null && problems.none { it.role == ContractRole.RecordSale }) {
            problems += ContractProblem.Missing(ContractRole.RecordSale)
        }
        val (payIn, payOut) = cashMovements(owned)
        return TillOperations(
            open = open(owned, session, saleContext),
            reserveNumbers = shape(ContractRole.ReserveNumbers) { it == setOf(Field.SESSION) },
            recordSale = recordSale,
            holdSale =
                shape(ContractRole.HoldSale) {
                    it.containsAll(listOf(Field.SESSION, Field.SALE_NUMBER, Field.ITEMS)) &&
                        Field.PAYMENTS !in it
                },
            deleteHeldSale = shape(ContractRole.DeleteHeldSale) { it == setOf(Field.SALE, Field.SESSION) },
            voidSale = shape(ContractRole.VoidSale) { it.containsAll(listOf(Field.SALE, Field.SHIFT, Field.SESSION)) },
            returnSale = shape(ContractRole.ReturnSale) { Field.RETURN_AGAINST in it && Field.SESSION in it },
            payIn = payIn,
            payOut = payOut,
            close = close(owned, session),
        )
    }

    /**
     * The open operation takes only session row fields, every field the page maps from the session,
     * and one leftover input: the amount.
     */
    private fun open(
        owned: List<OperationRef>,
        session: EnginePublishedQuery,
        saleContext: Map<String, String>,
    ): OpenSession? {
        val rowFields = session.allowedFields.toSet()
        val chosen = saleContext.values.distinct().filter { it != "name" }
        val matches =
            owned.filter { operation ->
                val fields = operation.inputs.keys
                val required = fields - Field.OPTIONAL_OPEN.toSet()
                fields.isNotEmpty() && required.all { it in rowFields } && chosen.all { it in fields }
            }
        val operation = only(ContractRole.Open, matches) { it.ref } ?: return null
        val leftover = (operation.inputs.keys - Field.OPTIONAL_OPEN.toSet()).filter { it !in chosen }
        val amount = leftover.singleOrNull() ?: return null
        return OpenSession(
            operation,
            amount,
            operation.inputs.getValue(amount).type,
            chosen,
            Field.OPTIONAL_OPEN.filter {
                it in
                    operation.inputs
            },
        )
    }

    /**
     * The close operation reads at least one session row field and takes one scalar the cashier counts,
     * plus any difference inputs.
     */
    private fun close(
        owned: List<OperationRef>,
        session: EnginePublishedQuery,
    ): CloseSession? {
        val rowFields = session.allowedFields.toSet()
        val matches =
            owned.mapNotNull { operation ->
                val fields = operation.inputs.keys
                val held = heldClose(operation)
                val rest = fields.filter { it !in rowFields && it !in Field.DIFFERENCE && it != held?.field }
                val count = rest.singleOrNull() ?: return@mapNotNull null
                val type = operation.inputs.getValue(count).type
                val fromRow = fields.filter { it in rowFields }
                if ((type != "number" && type != "string") || fromRow.isEmpty()) return@mapNotNull null
                val difference =
                    Field.DIFFERENCE
                        .filter {
                            it in operation.inputs
                        }.associateWith {
                            operation.inputs
                                .getValue(it)
                                .type
                                .orEmpty()
                        }
                CloseSession(
                    operation,
                    count,
                    type,
                    fromRow,
                    difference,
                    operation.inputs[Field.DIFFERENCE[0]]?.options.orEmpty(),
                    held,
                )
            }
        return only(ContractRole.Close, matches) { it.operation.ref }
    }

    /**
     * The list input whose entries are a held sale and a choice between two words: an entry field of text and
     * one that lists exactly two options, the one reading "keep" being the one that leaves the sale held.
     */
    private fun heldClose(operation: OperationRef): HeldClose? =
        operation.inputs.firstNotNullOfOrNull { (field, spec) -> heldEntry(field, spec) }

    private fun heldEntry(
        field: String,
        spec: InputSpec,
    ): HeldClose? {
        val choice = spec.entry.entries.singleOrNull { it.value.options.size == 2 }
        val sale = spec.entry.keys.singleOrNull { it != choice?.key }
        if (spec.type != "array" || choice == null || sale == null) return null
        val options = choice.value.options
        val keep = options.firstOrNull { it.equals("keep", ignoreCase = true) } ?: options[0]
        return HeldClose(field, sale, choice.key, keep, options.first { it != keep })
    }

    /**
     * The shift report queries, each the one that carries its fields. Payments by method are the query with exactly
     * a method, a count and a total (a query with more, such as one by account, is another report). Payments taken
     * and given back have the same shape, so the word "refund" in the name tells them apart, as the direction word
     * does for cash movements.
     */
    private fun shiftQueries(
        owned: List<EnginePublishedQuery>,
        saleContext: Map<String, String>,
    ): ShiftQueries {
        fun pick(
            role: ContractRole,
            vararg fields: String,
        ) = shaped(role, owned, saleContext, *fields)
        val perMethod = owned.filter { it.allowedFields.toSet() == setOf("method", "payment_count", "total") }
        val (given, taken) = perMethod.partition { "refund" in it.name.split('_') || "refunds" in it.name.split('_') }
        return ShiftQueries(
            header = pick(ContractRole.ShiftHeader, "register", "creation", "status", "shift"),
            closed = pick(ContractRole.ClosedReport, "z_number", "closing_count", "taken_out"),
            sales = pick(ContractRole.ReportSales, "sale_count", "gross"),
            payouts = pick(ContractRole.ReportPayouts, "payout_count", "reason", "total"),
            methods = only(ContractRole.PaymentTotals, taken) { it.name }?.let(::ref),
            refunds = only(ContractRole.RefundTotals, given) { it.name }?.let(::ref),
        )
    }

    /**
     * Cash in and out: operations with an amount, a reason list and one session input. Two operations that
     * differ only in the reasons they list are told apart by the direction word in their name; an operation
     * that takes a direction input serves both directions when neither has its own.
     */
    private fun cashMovements(owned: List<OperationRef>): Pair<CashMovement?, CashMovement?> {
        // A request for approval has a pay-out's shape but moves no cash: CashierApprovals finds it.
        // TEMPORARY name match (asksForApproval), to be replaced by Engine-published meanings (ticket E1c).
        val fitting =
            owned.filterNot { it.asksForApproval() }.mapNotNull { operation ->
                val inputs = operation.inputs
                val sessionFields = inputs.keys.filter { it !in CASH_NON_SESSION }
                val reasons = inputs[Field.REASON]?.options.orEmpty()
                if (Field.AMOUNT !in inputs || reasons.isEmpty() || sessionFields.size != 1) return@mapNotNull null
                CashMovement(
                    operation,
                    sessionFields[0],
                    inputs.getValue(Field.AMOUNT).type,
                    reasons,
                    Field.DIRECTION in inputs,
                )
            }
        val shared = only(ContractRole.PayIn, fitting.filter { it.takesDirection }) { it.operation.ref }
        val unplaced = fitting.filter { !it.takesDirection && it.operation.direction() == null }
        if (unplaced.size >
            1
        ) {
            problems += ContractProblem.Ambiguous(ContractRole.PayIn, unplaced.map { it.operation.ref })
        }

        fun forDirection(
            role: ContractRole,
            direction: Direction,
        ): CashMovement? {
            val own = fitting.filter { !it.takesDirection && it.operation.direction() == direction }
            return only(role, own) { it.operation.ref } ?: shared.takeIf { own.isEmpty() }
        }
        return forDirection(ContractRole.PayIn, Direction.In) to forDirection(ContractRole.PayOut, Direction.Out)
    }

    private fun OperationRef.direction(): Direction? {
        val words = ref.substringAfterLast('~').split('_')
        return when {
            "in" in words -> Direction.In
            "out" in words -> Direction.Out
            else -> null
        }
    }
}
