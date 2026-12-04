package com.kora.mobile.domain.till

import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

/** One line of a sale to send: the catalogue row it was picked from and how many. */
data class DraftLine(
    val row: JSONObject,
    val quantity: Int,
)

/** A sale as the cashier has it: lines, the total they add to, its number and the money it is in. */
data class SaleDraft(
    val lines: List<DraftLine>,
    val total: Money,
    val number: String?,
    val currency: Currency?,
)

/** When a sale was held, what it is called and who held it. A null name or cashier is left to the Engine. */
data class HeldStamp(
    val at: String,
    val name: String? = null,
    val by: String? = null,
)

/**
 * Puts the sale and hold inputs together from what the Engine publishes: the line mapping of the sale operation's
 * `line_entry` presentation, the operations' input schemas and the session fields the page maps into them. Only
 * inputs a schema takes are filled; a schema that takes more than this fills gets the queue's own check.
 */
@Suppress("TooManyFunctions")
class SaleInputs(
    private val catalog: EngineApplicationCatalog,
    private val saleOperation: OperationRef?,
    private val context: Map<String, String>,
) {
    private val lineEntry: JSONObject? =
        catalog.operations
            .firstOrNull { it.operationRef == saleOperation?.ref }
            ?.presentation
            ?.optJSONObject(LINE_ENTRY)
    private val itemMap: Map<String, String> =
        lineEntry?.optJSONObject("item_map")?.let { map -> map.keys().asSequence().associateWith { map.getString(it) } }
            ?: emptyMap()
    private val quantityField: String = lineEntry?.optString("quantity_field").orEmpty().ifEmpty { QUANTITY }

    /** The catalogue row field that names an item: the one the line maps to the line's text field. */
    val keyField: String
        get() {
            val lines = saleOperation?.let(::properties)?.let(::lineProperties) ?: JSONObject()
            val target = itemMap.keys.firstOrNull { lines.optJSONObject(it)?.optString("type") == "string" }
            return target?.let(itemMap::get) ?: DEFAULT_KEY
        }

    /** The cash entry of the sale's payment method list; the first listed method when none reads as cash. */
    private fun cashMethod(payment: JSONObject?): String? {
        val methods = payment?.optJSONObject("properties")?.optJSONObject(METHOD)?.optJSONArray("enum") ?: return null
        val all = (0 until methods.length()).map { methods.getString(it) }
        return all.firstOrNull { it.equals(CASH, ignoreCase = true) } ?: all.firstOrNull()
    }

    /** The sale operation's input for a cash sale of [draft] on [session]. */
    fun sale(
        operation: OperationRef,
        draft: SaleDraft,
        session: JSONObject,
    ): JSONObject {
        val props = properties(operation)
        val input = base(props, draft, session)
        val payments = paymentsOf(props)
        if (payments != null) {
            val line = payments.second.optJSONObject("properties") ?: JSONObject()
            val payment = JSONObject()
            cashMethod(payments.second)?.let { payment.put(METHOD, it) }
            if (line.has(AMOUNT)) payment.put(AMOUNT, major(draft.total, draft.currency))
            if (line.has(CURRENCY) && draft.currency != null) payment.put(CURRENCY, draft.currency.code)
            input.put(payments.first, JSONArray().put(payment))
        }
        return input
    }

    /** The hold operation's input: the same lines and context, no payment, and who held it, when and as what. */
    fun hold(
        operation: OperationRef,
        draft: SaleDraft,
        session: JSONObject,
        held: HeldStamp,
    ): JSONObject {
        val props = properties(operation)
        val input = base(props, draft, session)
        if (props.has(HELD_AT)) input.put(HELD_AT, held.at)
        if (props.has(HELD_NAME) && held.name != null) input.put(HELD_NAME, held.name)
        if (props.has(HELD_BY) && held.by != null) input.put(HELD_BY, held.by)
        return input
    }

    /** The input that deletes the held [sale]: its number and the session fields the page maps into the operation. */
    fun deleteHeld(
        operation: OperationRef,
        sale: String,
        session: JSONObject,
    ): JSONObject {
        val props = properties(operation)
        val input = JSONObject()
        if (props.has(SALE)) input.put(SALE, sale)
        fromSession(props, session, input)
        return input
    }

    /** The held list query's input: only the inputs it takes, filled from the session like the sale's. */
    fun heldQuery(
        query: QueryRef,
        session: JSONObject,
    ): JSONObject {
        val input = JSONObject()
        context.forEach { (name, field) ->
            if (name in query.inputs && !session.isNull(field)) input.put(name, session.get(field))
        }
        return input
    }

    private fun fromSession(
        props: JSONObject,
        session: JSONObject,
        input: JSONObject,
    ) = context.forEach { (name, field) ->
        if (props.has(name) && !session.isNull(field)) input.put(name, session.get(field))
    }

    private fun base(
        props: JSONObject,
        draft: SaleDraft,
        session: JSONObject,
    ): JSONObject {
        val input = JSONObject()
        val lines = lineProperties(props)
        input.put(linesField(), JSONArray(draft.lines.map { line(it, lines) }))
        fromSession(props, session, input)
        if (props.has(SALE_NUMBER) && draft.number != null) input.put(SALE_NUMBER, draft.number)
        if (props.has(CURRENCY) && draft.currency != null) input.put(CURRENCY, draft.currency.code)
        return input
    }

    private fun line(
        line: DraftLine,
        props: JSONObject,
    ): JSONObject {
        val out = JSONObject()
        itemMap.forEach { (target, source) ->
            if (props.length() == 0 || props.has(target)) {
                out.put(target, typed(line.row.opt(source), props.optJSONObject(target)))
            }
        }
        out.put(quantityField, line.quantity)
        return out
    }

    private fun typed(
        value: Any?,
        schema: JSONObject?,
    ): Any =
        when (schema?.optString("type")) {
            "number", "integer" -> number(value?.toString().orEmpty())
            else -> value?.toString().orEmpty()
        }

    private fun number(text: String): Any {
        val decimal = text.toBigDecimalOrNull() ?: return 0
        return if (decimal.stripTrailingZeros().scale() <= 0) decimal.toLong() else decimal.toDouble()
    }

    private fun major(
        amount: Money,
        currency: Currency?,
    ): Any {
        val decimals = (currency ?: Currency.PLAIN).decimals
        return number(BigDecimal(amount.minor).movePointLeft(decimals).toPlainString())
    }

    private fun linesField(): String = lineEntry?.optString("lines_path")?.takeIf(String::isNotEmpty) ?: ITEMS

    private fun lineProperties(props: JSONObject): JSONObject =
        props.optJSONObject(linesField())?.optJSONObject("items")?.optJSONObject("properties") ?: JSONObject()

    /** The array input whose entries take a payment method, with its entry schema. */
    private fun paymentsOf(props: JSONObject): Pair<String, JSONObject>? =
        props.keys().asSequence().firstNotNullOfOrNull { name ->
            val entry = props.optJSONObject(name)?.optJSONObject("items")
            if (entry?.optJSONObject("properties")?.has(METHOD) == true) name to entry else null
        }

    private fun properties(operation: OperationRef): JSONObject {
        val ref = catalog.operations.firstOrNull { it.operationRef == operation.ref }?.inputSchema
        return catalog.schemas
            .firstOrNull { it.ref == ref }
            ?.schema
            ?.optJSONObject("properties") ?: JSONObject()
    }

    private companion object {
        const val LINE_ENTRY = "line_entry"
        const val QUANTITY = "quantity"
        const val DEFAULT_KEY = "name"
        const val ITEMS = "items"
        const val METHOD = "method"
        const val CASH = "cash"
        const val AMOUNT = "amount"
        const val CURRENCY = "currency"
        const val HELD_AT = "held_at"
        const val HELD_NAME = "held_name"
        const val HELD_BY = "held_by"
        const val SALE = "sale"
        const val SALE_NUMBER = "sale_number"
    }
}
