package com.kora.mobile.feature.till

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.data.RowsLoad
import com.kora.mobile.data.TillRepository
import com.kora.mobile.data.newIntentKey
import com.kora.mobile.data.textOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.OpenSession
import com.kora.mobile.domain.till.TillContract
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** What the gate reads and writes. A null read means the contract does not publish that query. */
interface TillOpening {
    suspend fun session(): RowsLoad

    suspend fun counters(): RowsLoad?

    suspend fun lastClose(input: JSONObject): RowsLoad?

    suspend fun send(
        body: JSONObject,
        key: String,
    ): ExecuteResult
}

/** The queries and operation the gate needs from the contract, and who and what money it shows. */
data class OpeningSetup(
    val open: OpenSession?,
    val lastCloseInputs: List<String>,
    val currency: Currency,
    val cashierName: String?,
)

enum class GateProblem { CannotCheck, NotSetUp, NoCounters }

sealed interface SessionGateState {
    data object Checking : SessionGateState

    /** A session is open. [openedFloat] is set when this gate just opened it, for the "Till open" notice. */
    data class Open(
        val session: JSONObject,
        val openedFloat: String? = null,
    ) : SessionGateState

    data class Opening(
        val form: OpenTillUiState,
    ) : SessionGateState

    data class Problem(
        val kind: GateProblem,
    ) : SessionGateState
}

/**
 * Decides between "a session is open" and "open the till first". Opening is saved under one key per input,
 * kept until the Engine shows the session, so a retry never opens twice.
 */
class SessionGateViewModel(
    private val source: TillOpening,
    private val setup: OpeningSetup,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val mutable = MutableStateFlow<SessionGateState>(SessionGateState.Checking)
    val state: StateFlow<SessionGateState> = mutable.asStateFlow()
    private var attempt: Pair<String, String>? = null

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            mutable.value = SessionGateState.Checking
            val session = (source.session() as? RowsLoad.Loaded)?.rows
            mutable.value =
                when {
                    session == null -> SessionGateState.Problem(GateProblem.CannotCheck)
                    session.isNotEmpty() -> SessionGateState.Open(session.first())
                    else -> prepare()
                }
        }
    }

    fun onAmount(text: String) = update { it.copy(amount = text, problem = null) }

    fun onCounter(id: String) {
        update { it.copy(counterId = id, lastClose = null, problem = null) }
        viewModelScope.launch { loadLastClose(id) }
    }

    fun onOpen() {
        val form = (mutable.value as? SessionGateState.Opening)?.form ?: return
        val open = setup.open
        if (form.busy || open == null || !form.canOpen) return
        val body = JSONObject()
        form.counter?.input?.forEach { (field, value) -> body.put(field, value) }
        body.put(open.amountField, amountValue(open, form.amount))
        val signature = body.toString()
        if (attempt?.first != signature) attempt = signature to newIntentKey()
        update { it.copy(busy = true, problem = null) }
        viewModelScope.launch { send(body, attempt?.second.orEmpty(), form) }
    }

    private suspend fun send(
        body: JSONObject,
        key: String,
        form: OpenTillUiState,
    ) {
        when (source.send(body, key)) {
            is ExecuteResult.Refused, ExecuteResult.NotPublished -> return fail(OpenTillProblem.CannotOpen)
            ExecuteResult.NeedsConnection -> return fail(OpenTillProblem.Waiting)
            is ExecuteResult.Completed, ExecuteResult.NotFinished -> Unit
        }
        val row = (source.session() as? RowsLoad.Loaded)?.rows?.firstOrNull() ?: return fail(OpenTillProblem.Waiting)
        attempt = null
        val amount = minorOf(form.amount, setup.currency)
        mutable.value = SessionGateState.Open(row, Money(amount).format(setup.currency))
    }

    private fun fail(problem: OpenTillProblem) = update { it.copy(busy = false, problem = problem) }

    private suspend fun prepare(): SessionGateState {
        val open = setup.open ?: return SessionGateState.Problem(GateProblem.NotSetUp)
        val counters = countersOf(open.chosen)
        if (counters == null || (open.chosen.isNotEmpty() && counters.isEmpty())) {
            return SessionGateState.Problem(GateProblem.NoCounters)
        }
        val form =
            OpenTillUiState(
                currency = setup.currency,
                clock = LocalDateTime.now(clock).format(DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.UK)),
                cashierName = setup.cashierName,
                counters = counters,
                counterId = counters.singleOrNull()?.id,
            )
        mutable.value = SessionGateState.Opening(form)
        if (counters.size <= 1) loadLastClose(form.counterId)
        return mutable.value
    }

    /** The counters to pick from; empty when the operation needs none, null when they cannot be read. */
    private suspend fun countersOf(chosen: List<String>): List<CounterOption>? {
        if (chosen.isEmpty()) return emptyList()
        val load = source.counters() as? RowsLoad.Loaded
        return load?.rows?.mapNotNull { counterOf(it, chosen) }
    }

    private suspend fun loadLastClose(counterId: String?) {
        val input = JSONObject()
        val counter = (mutable.value as? SessionGateState.Opening)?.form?.counters?.firstOrNull { it.id == counterId }
        setup.lastCloseInputs.forEach { field -> counter?.input?.get(field)?.let { input.put(field, it) } }
        val row = (source.lastClose(input) as? RowsLoad.Loaded)?.rows?.firstOrNull() ?: return
        val left = row.textOrNull("left_in_drawer")?.let { minorOf(it, setup.currency) } ?: return
        val whenClosed = closedWhen(row.textOrNull("closed_at"), clock)
        val close = LastClose(row.textOrNull("cashier_name"), whenClosed, Money(left).format(setup.currency))
        update { form -> if (form.counterId == counterId) form.copy(lastClose = close) else form }
    }

    private fun update(change: (OpenTillUiState) -> OpenTillUiState) =
        mutable.update { current ->
            if (current is SessionGateState.Opening) SessionGateState.Opening(change(current.form)) else current
        }
}

/** Where the previous close falls relative to today. */
private fun closedWhen(
    closedAt: String?,
    clock: Clock,
): ClosedWhen {
    val closed = closedAt?.let { localTime(it, clock) } ?: return ClosedWhen.Unknown
    val today = LocalDateTime.now(clock).toLocalDate()
    return if (closed.toLocalDate() == today.minusDays(1)) {
        ClosedWhen.LastNight(closed.format(DateTimeFormatter.ofPattern("HH:mm")))
    } else {
        ClosedWhen.On(closed.format(DateTimeFormatter.ofPattern("d MMM", Locale.UK)))
    }
}

internal fun localTime(
    text: String,
    clock: Clock,
): LocalDateTime? =
    try {
        OffsetDateTime.parse(text).atZoneSameInstant(clock.zone).toLocalDateTime()
    } catch (_: DateTimeParseException) {
        try {
            LocalDateTime.parse(text.replace(' ', 'T'))
        } catch (_: DateTimeParseException) {
            null
        }
    }

/** The inputs a counter row fills: each named field, or the row's own name for the one the row lacks. */
private fun counterOf(
    row: JSONObject,
    chosen: List<String>,
): CounterOption? {
    val name = row.textOrNull("name")
    val missing = chosen.filter { row.textOrNull(it) == null }
    if (missing.size > 1 || (missing.size == 1 && name == null)) return null
    val input = chosen.associateWith { row.textOrNull(it) ?: name.orEmpty() }
    val label =
        row.keys().asSequence().firstOrNull { field ->
            field != "name" && field !in chosen && row.opt(field) is String && row.textOrNull(field) != null
        }
    return CounterOption(name ?: input.values.joinToString("/"), label?.let(row::optString) ?: name.orEmpty(), input)
}

internal fun minorOf(
    text: String,
    currency: Currency,
): Long =
    (text.toBigDecimalOrNull() ?: BigDecimal.ZERO)
        .movePointRight(currency.decimals)
        .setScale(0, RoundingMode.HALF_UP)
        .toLong()

/** The amount as the operation's schema types it: text, or a number. */
private fun amountValue(
    open: OpenSession,
    text: String,
): Any {
    val amount = text.toBigDecimalOrNull() ?: BigDecimal.ZERO
    return when {
        open.amountType == "string" -> amount.toPlainString()
        amount.stripTrailingZeros().scale() <= 0 -> amount.toLong()
        else -> amount.toDouble()
    }
}

/** Reads and writes the till through [repository] for one workspace and its published catalogue. */
class RepositoryTillOpening(
    private val repository: TillRepository,
    private val scope: Scope,
    private val catalog: EngineApplicationCatalog,
    private val contract: TillContract,
) : TillOpening {
    override suspend fun session() = repository.load(scope, catalog, contract.session)

    override suspend fun counters() = contract.registers?.let { repository.load(scope, catalog, it) }

    override suspend fun lastClose(input: JSONObject) =
        contract.lastClose?.let { repository.load(scope, catalog, it, input) }

    override suspend fun send(
        body: JSONObject,
        key: String,
    ): ExecuteResult {
        val open = contract.operations.open ?: return ExecuteResult.NotPublished
        return repository.execute(scope, catalog, open.operation, body, key)
    }
}
