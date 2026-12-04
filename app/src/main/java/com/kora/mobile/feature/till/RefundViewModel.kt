package com.kora.mobile.feature.till

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.newIntentKey
import com.kora.mobile.data.textOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** When a sale was made, in the words the page shows: today with the time, else the date. */
sealed interface SaleWhen {
    data class Today(
        val time: String,
    ) : SaleWhen

    data class On(
        val text: String,
    ) : SaleWhen

    data object Unknown : SaleWhen
}

/** One line of the sale that still has something to give back. [id] is the line's own row name. */
data class RefundLine(
    val id: String,
    val item: String,
    val quantity: BigDecimal,
    val row: JSONObject,
    val amount: Money,
    val selected: Boolean = false,
)

/** The sale as the page draws it. [method] is how it was paid, from the sale's own payments. */
data class RefundSale(
    val number: String,
    val register: String?,
    val whenSold: SaleWhen,
    val method: String?,
    val customer: String?,
    val cashier: String?,
    val lines: List<RefundLine>,
)

sealed interface RefundLookup {
    data object Idle : RefundLookup

    data object Searching : RefundLookup

    data object NotFound : RefundLookup

    data object Unavailable : RefundLookup

    data class Found(
        val sale: RefundSale,
    ) : RefundLookup
}

sealed interface RefundProblem {
    data object NoLines : RefundProblem

    data object ReasonRequired : RefundProblem

    data object Offline : RefundProblem

    data object NotConfirmed : RefundProblem

    /** The Engine's own [message], or null when it gave none. */
    data class Refused(
        val message: String?,
    ) : RefundProblem
}

data class RefundUiState(
    val currency: Currency,
    val reasons: List<String>,
    val receipt: String = "",
    val lookup: RefundLookup = RefundLookup.Idle,
    val reason: String? = null,
    val restock: Boolean = false,
    val busy: Boolean = false,
    val problem: RefundProblem? = null,
    /** Set after a refund went through: the total handed back, shown once as a toast. */
    val refunded: Money? = null,
    val connection: TillConnection = TillConnection.Online,
) {
    private val lines: List<RefundLine>
        get() {
            val sale = (lookup as? RefundLookup.Found)?.sale
            return sale?.lines.orEmpty().filter { it.selected }
        }

    val total: Money get() = Money(lines.sumOf { it.amount.minor })
    val anySelected: Boolean get() = lines.isNotEmpty()
}

/** What the view model needs to build the operation's input. */
class RefundParts(
    val contract: RefundContract,
    val currency: Currency,
    val session: JSONObject,
)

/**
 * Refund a sale: find it by receipt number, tick the lines, say why, give the money back in cash. The refund keeps one
 * intent key per exact choice until the Engine has it, so a retry never refunds twice.
 */
@Suppress("TooManyFunctions")
class RefundViewModel(
    private val source: RefundSource,
    private val parts: RefundParts,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val mutable = MutableStateFlow(RefundUiState(parts.currency, parts.contract.reasons))
    val state: StateFlow<RefundUiState> = mutable.asStateFlow()
    private var search: Job? = null
    private var attempt: Pair<String, String>? = null

    /** Typing looks the sale up after a short pause; [onFind] looks it up now. */
    fun onReceiptChange(text: String) {
        search?.cancel()
        mutable.update { it.copy(receipt = text, lookup = RefundLookup.Idle, problem = null, refunded = null) }
        if (text.isBlank()) return
        search =
            viewModelScope.launch {
                delay(TYPING_PAUSE_MILLIS)
                find(text.trim())
            }
    }

    fun onFind() {
        val text = state.value.receipt.trim()
        if (text.isEmpty()) return
        search?.cancel()
        search = viewModelScope.launch { find(text) }
    }

    private suspend fun find(text: String) {
        mutable.update { it.copy(lookup = RefundLookup.Searching, problem = null) }
        val result = source.find(text)
        if (state.value.receipt.trim() != text) return
        val lookup =
            when (result) {
                is SaleLookup.Found -> RefundLookup.Found(sale(result))
                SaleLookup.NotFound -> RefundLookup.NotFound
                SaleLookup.Unavailable -> RefundLookup.Unavailable
            }
        val connection = if (lookup == RefundLookup.Unavailable) TillConnection.Offline else TillConnection.Online
        mutable.update { it.copy(lookup = lookup, connection = connection) }
    }

    fun onToggleLine(id: String) =
        updateSale { sale ->
            sale.copy(lines = sale.lines.map { if (it.id == id) it.copy(selected = !it.selected) else it })
        }

    fun onReason(reason: String) = mutable.update { it.copy(reason = reason, problem = null) }

    fun onToggleRestock() = mutable.update { it.copy(restock = !it.restock) }

    fun onMessageShown() = mutable.update { it.copy(refunded = null) }

    /** Sends the refund once the lines and the reason are chosen. Ignored while a send is running. */
    fun onRefund() {
        val current = state.value
        val sale = (current.lookup as? RefundLookup.Found)?.sale ?: return
        val reason = current.reason
        val problem =
            when {
                !current.anySelected -> RefundProblem.NoLines
                reason == null -> RefundProblem.ReasonRequired
                else -> null
            }
        if (current.busy) return
        if (problem != null || reason == null) {
            mutable.update { it.copy(problem = problem) }
            return
        }
        val input = input(sale, reason, current)
        val signature = input.toString()
        if (attempt?.first != signature) attempt = signature to newIntentKey()
        mutable.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch { finish(source.send(input, attempt?.second.orEmpty()), current.total) }
    }

    private fun finish(
        outcome: RefundOutcome,
        total: Money,
    ) {
        if (outcome is RefundOutcome.Done) attempt = null
        mutable.update { settled(it, outcome, total) }
    }

    private fun settled(
        current: RefundUiState,
        outcome: RefundOutcome,
        total: Money,
    ): RefundUiState =
        when (outcome) {
            is RefundOutcome.Done ->
                RefundUiState(parts.currency, parts.contract.reasons, refunded = total, connection = current.connection)
            is RefundOutcome.Refused -> current.copy(busy = false, problem = RefundProblem.Refused(outcome.message))
            RefundOutcome.NeedsConnection ->
                current.copy(busy = false, problem = RefundProblem.Offline, connection = TillConnection.Offline)
            RefundOutcome.NotFinished -> current.copy(busy = false, problem = RefundProblem.NotConfirmed)
        }

    private fun updateSale(change: (RefundSale) -> RefundSale) =
        mutable.update {
            val found = it.lookup as? RefundLookup.Found ?: return@update it
            it.copy(lookup = RefundLookup.Found(change(found.sale)), problem = null)
        }

    private fun sale(found: SaleLookup.Found): RefundSale {
        val head = found.sale
        val currency = parts.currency
        val lines =
            found.lines.mapNotNull { row ->
                val left = row.decimal("remaining_quantity")
                val price = row.decimal("unit_price")
                if (left.signum() <= 0) return@mapNotNull null
                val minor = price.multiply(left).movePointRight(currency.decimals).setScale(0, RoundingMode.HALF_UP)
                val amount = Money(minor.toLong())
                RefundLine(row.optString("name"), row.optString("item"), left, row, amount)
            }
        return RefundSale(
            number = head.optString("name"),
            register = head.textOrNull("register"),
            whenSold = whenSold(head.textOrNull("creation")),
            method = found.payments.firstNotNullOfOrNull { it.textOrNull("method") },
            customer = head.textOrNull("customer_name") ?: head.textOrNull("customer"),
            cashier = head.textOrNull("owner_name"),
            lines = lines,
        )
    }

    private fun input(
        sale: RefundSale,
        reason: String,
        current: RefundUiState,
    ): JSONObject {
        val contract = parts.contract
        val input = JSONObject()
        contract.context.forEach { (name, field) ->
            val known = name in contract.operation.inputs
            if (known && !parts.session.isNull(field)) input.put(name, parts.session.get(field))
        }
        sale.register?.let { if ("register" in contract.operation.inputs) input.put("register", it) }
        input.put("return_against", sale.number)
        input.put("reason", reason)
        if ("restock" in contract.operation.inputs) input.put("restock", current.restock)
        val chosen = sale.lines.filter { it.selected }
        input.put("items", JSONArray(chosen.map(::itemInput)))
        input.put("payments", JSONArray().put(paymentInput(current.total)))
        return input
    }

    private fun itemInput(line: RefundLine): JSONObject {
        val out = JSONObject()
        val entries =
            mapOf(
                "item" to line.row.opt("item"),
                "quantity" to number(line.quantity),
                "unit_price" to line.row.opt("unit_price"),
                "amount" to number(major(line.amount)),
                "currency" to parts.currency.code.takeIf(String::isNotEmpty),
            )
        return fill(out, entries, parts.contract.itemInputs)
        return out
    }

    private fun paymentInput(total: Money): JSONObject {
        val out = JSONObject()
        val entries =
            mapOf(
                "method" to parts.contract.cashMethod,
                "amount" to number(major(total)),
                "currency" to parts.currency.code.takeIf(String::isNotEmpty),
            )
        return fill(out, entries, parts.contract.paymentInputs)
    }

    /** Puts each entry the schema takes (and that has a value) into [out]. */
    private fun fill(
        out: JSONObject,
        entries: Map<String, Any?>,
        takes: Set<String>,
    ): JSONObject {
        entries.forEach { (name, value) -> if (name in takes && value != null) out.put(name, value) }
        return out
    }

    private fun major(amount: Money) = BigDecimal(amount.minor).movePointLeft(parts.currency.decimals)

    private fun whenSold(text: String?): SaleWhen {
        val moment = text?.let(::parseMoment) ?: return SaleWhen.Unknown
        val time = moment.format(DateTimeFormatter.ofPattern("HH:mm", Locale.UK))
        return if (moment.toLocalDate() == LocalDate.now(clock)) {
            SaleWhen.Today(time)
        } else {
            SaleWhen.On(moment.format(DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.UK)))
        }
    }

    private fun parseMoment(text: String): LocalDateTime? =
        try {
            OffsetDateTime.parse(text).atZoneSameInstant(clock.zone).toLocalDateTime()
        } catch (_: DateTimeParseException) {
            try {
                LocalDateTime.parse(text.replace(' ', 'T'))
            } catch (_: DateTimeParseException) {
                null
            }
        }

    private companion object {
        const val TYPING_PAUSE_MILLIS = 500L
    }
}

private fun JSONObject.decimal(field: String): BigDecimal = optString(field).toBigDecimalOrNull() ?: BigDecimal.ZERO

/** A whole number as a long and anything else as a double, so the JSON reads like a typed number. */
private fun number(value: BigDecimal): Any =
    if (value.stripTrailingZeros().scale() <= 0) value.toLong() else value.toDouble()

/** What the refund page can do; the owner of the state decides what each one means. */
@Suppress("LongParameterList")
class RefundActions(
    val onReceiptChange: (String) -> Unit,
    val onFind: () -> Unit,
    val onToggleLine: (String) -> Unit,
    val onReason: (String) -> Unit,
    val onToggleRestock: () -> Unit,
    val onRefund: () -> Unit,
    val onMessageShown: () -> Unit,
    val onBack: () -> Unit,
)
