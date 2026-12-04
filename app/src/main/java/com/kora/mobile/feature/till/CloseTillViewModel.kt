package com.kora.mobile.feature.till

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.data.QueueResult
import com.kora.mobile.data.RowsLoad
import com.kora.mobile.data.TillRepository
import com.kora.mobile.data.newIntentKey
import com.kora.mobile.data.textOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.CloseSession
import com.kora.mobile.domain.till.OperationRef
import com.kora.mobile.domain.till.QueryRef
import com.kora.mobile.domain.till.TillContract
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private const val REASON = "difference_reason"
private const val NOTE = "difference_note"
private const val LEFT = "left_in_drawer"

/** What the second step needs before the till is closed. A null part is not published or could not be read. */
data class ClosePreview(
    val expected: JSONObject? = null,
    val held: List<JSONObject>? = null,
    val salesCount: Int? = null,
    val counter: String? = null,
)

/** What the report page reads. */
fun interface ReportDesk {
    suspend fun report(): ReportRows
}

/** What closing the till reads and writes. */
interface ClosingDesk : ReportDesk {
    suspend fun preview(): ClosePreview

    /** Closes the till under [key]; the same key never closes twice. */
    suspend fun close(
        body: JSONObject,
        key: String,
    ): ExecuteResult
}

enum class CloseStep { Count, Difference, Report, Closed }

/** Why the till was not closed. The cashier keeps the form and may try again. */
sealed interface CloseProblem {
    /** The Engine refused; [message] is its own words, empty when it sent none. */
    data class Refused(
        val message: String,
    ) : CloseProblem

    data object NeedsConnection : CloseProblem

    /** The Engine has not finished; a retry under the same key is safe. */
    data object NotConfirmed : CloseProblem
}

/** One held sale and what to do with it. */
data class HeldChoice(
    val sale: String,
    val name: String,
    val total: Money?,
    val void: Boolean = false,
)

/** The close screen's closing facts: where, who, when, and the cash left for the next shift. */
data class ClosedInfo(
    val counter: String?,
    val cashier: String?,
    val time: String,
    val left: Money?,
)

/** Who and what money the close screens show. [since] is the shift start already written out. */
data class CloseSetup(
    val close: CloseSession,
    val session: JSONObject,
    val currency: Currency,
    val cashier: String?,
    val since: String?,
)

data class CloseTillUiState(
    val currency: Currency,
    val step: CloseStep = CloseStep.Count,
    val since: String? = null,
    val cashier: String? = null,
    val counter: String? = null,
    val salesCount: Int? = null,
    val counted: String = "",
    val countError: Boolean = false,
    val loading: Boolean = false,
    val cash: CashCheck? = null,
    /** The Engine's reasons for a difference; empty when the operation takes none. */
    val reasons: List<String> = emptyList(),
    val takesNote: Boolean = false,
    val takesLeft: Boolean = false,
    val reason: String? = null,
    val reasonError: Boolean = false,
    val note: String = "",
    val left: String = "",
    val held: List<HeldChoice> = emptyList(),
    val busy: Boolean = false,
    val problem: CloseProblem? = null,
    val report: ShiftReportUi? = null,
    val closed: ClosedInfo? = null,
) {
    /** Only a cash difference asks why. */
    val needsReason: Boolean get() = reasons.isNotEmpty() && (cash?.difference?.minor ?: 0L) != 0L
}

/**
 * Counts the cash blind, compares it with what the till expects, closes the till and shows the Z report. The
 * intent key is kept for one body: a retry after a lost answer never closes twice; a changed input is a new intent.
 */
@Suppress("TooManyFunctions")
class CloseTillViewModel(
    private val desk: ClosingDesk,
    private val setup: CloseSetup,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val close = setup.close
    private val mutable =
        MutableStateFlow(
            CloseTillUiState(
                currency = setup.currency,
                since = setup.since,
                cashier = setup.cashier,
                reasons = close.differenceReasons,
                takesNote = NOTE in close.difference,
                takesLeft = LEFT in close.difference,
            ),
        )
    val state: StateFlow<CloseTillUiState> = mutable.asStateFlow()
    private var attempt: Pair<String, String>? = null

    fun onCount(text: String) = mutable.update { it.copy(counted = text, countError = false) }

    /** Counted: read what the till expects and the held sales, then show the difference. */
    fun onNext() {
        val form = mutable.value
        val counted = setup.currency.minorUnits(form.counted)
        if (form.loading) return
        if (counted == null) return mutable.update { it.copy(countError = true) }
        mutable.update { it.copy(loading = true, problem = null) }
        viewModelScope.launch {
            val preview = desk.preview()
            mutable.update { it.withPreview(preview, counted) }
        }
    }

    private fun CloseTillUiState.withPreview(
        preview: ClosePreview,
        counted: Money,
    ) = copy(
        step = CloseStep.Difference,
        loading = false,
        salesCount = preview.salesCount,
        cash = cashCheckOf(preview.expected, counted, currency),
        reason = null,
        // Without published keep and void values the close has no such step: held sales stay as they are.
        held = if (close.held == null) emptyList() else preview.held.orEmpty().map { it.toChoice(currency) },
        counter = preview.counter,
    )

    /** Back from the difference to the count; the count is kept. From the count the screen leaves. */
    fun onRecount() = mutable.update { if (it.busy) it else it.copy(step = CloseStep.Count, problem = null) }

    fun onReason(reason: String) = mutable.update { it.copy(reason = reason, reasonError = false, problem = null) }

    fun onNote(text: String) = mutable.update { it.copy(note = text, problem = null) }

    fun onLeft(text: String) = mutable.update { it.copy(left = text, problem = null) }

    fun onHeld(
        sale: String,
        void: Boolean,
    ) = mutable.update { form ->
        form.copy(held = form.held.map { if (it.sale == sale) it.copy(void = void) else it }, problem = null)
    }

    fun onClose() {
        val form = mutable.value
        if (form.busy || form.step != CloseStep.Difference) return
        val body = bodyOf(form)
        val signature = body.toString()
        if (attempt?.first != signature) attempt = signature to newIntentKey()
        val key = attempt?.second.orEmpty()
        mutable.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch { send(body, key, form) }
    }

    private suspend fun send(
        body: JSONObject,
        key: String,
        form: CloseTillUiState,
    ) {
        val result = desk.close(body, key)
        if (result is ExecuteResult.Completed) attempt = null
        when (result) {
            is ExecuteResult.Completed -> finish(form)
            is ExecuteResult.Refused -> problem(CloseProblem.Refused(result.error.message), form)
            ExecuteResult.NeedsConnection -> problem(CloseProblem.NeedsConnection, form)
            ExecuteResult.NotFinished -> problem(CloseProblem.NotConfirmed, form)
            ExecuteResult.NotPublished -> problem(CloseProblem.Refused(""), form)
        }
    }

    private fun problem(
        problem: CloseProblem,
        form: CloseTillUiState,
    ) = mutable.update {
        it.copy(busy = false, problem = problem, reasonError = problem is CloseProblem.Refused && form.pendingReason())
    }

    private fun CloseTillUiState.pendingReason() = needsReason && reason == null

    /** The till is closed: read the Z report; with nothing to show, go straight to "till closed". */
    private suspend fun finish(form: CloseTillUiState) {
        val report = buildReport(desk.report(), setup.currency, setup.cashier, clock).takeUnless { it.isEmpty }
        val time = report?.to ?: LocalDateTime.now(clock).format(DateTimeFormatter.ofPattern("HH:mm"))
        val left = form.left.takeIf { form.takesLeft }?.let { setup.currency.minorUnits(it) }
        val info = ClosedInfo(form.counter ?: report?.counter, setup.cashier, time, left)
        mutable.update {
            it.copy(
                busy = false,
                report = report,
                closed = info,
                step = if (report == null) CloseStep.Closed else CloseStep.Report,
            )
        }
    }

    /** Done on the Z report. */
    fun onReportDone() = mutable.update { it.copy(step = CloseStep.Closed) }

    /** "See Z report" on the closed page; there is nothing to see when no report could be read. */
    fun onSeeReport() = mutable.update { if (it.report != null) it.copy(step = CloseStep.Report) else it }

    private fun bodyOf(form: CloseTillUiState): JSONObject {
        val body = JSONObject()
        close.sessionFields.forEach { field -> setup.session.opt(field)?.let { body.put(field, it) } }
        body.put(close.countField, amountValue(close.countType, form.counted))
        if (REASON in close.difference && form.needsReason) form.reason?.let { body.put(REASON, it) }
        if (NOTE in close.difference && form.note.isNotBlank()) body.put(NOTE, form.note.trim())
        val left = form.left.takeIf { LEFT in close.difference && it.isNotBlank() }
        if (left != null) body.put(LEFT, amountValue(close.difference[LEFT], left))
        val held = close.held
        if (held != null && form.held.isNotEmpty()) {
            val entries =
                form.held.map {
                    val action = if (it.void) held.void else held.keep
                    JSONObject().put(held.saleField, it.sale).put(held.actionField, action)
                }
            body.put(held.field, JSONArray(entries))
        }
        return body
    }
}

private fun JSONObject.toChoice(currency: Currency) =
    HeldChoice(
        sale = textOrNull("name").orEmpty(),
        name = textOrNull("held_name") ?: textOrNull("name").orEmpty(),
        total = textOrNull("total")?.let { Money(minorOf(it, currency)) },
    )

/** The X report: loading, the report, or why there is none. */
sealed interface XReportState {
    data object Loading : XReportState

    data class Loaded(
        val report: ShiftReportUi,
    ) : XReportState

    data object Unavailable : XReportState
}

/** Reads the totals so far for the open shift; the shift stays open. */
class XReportViewModel(
    private val desk: ReportDesk,
    private val currency: Currency,
    private val cashier: String?,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val mutable = MutableStateFlow<XReportState>(XReportState.Loading)
    val state: StateFlow<XReportState> = mutable.asStateFlow()

    /** Reads the totals now; the page asks every time it opens. */
    fun load() {
        mutable.value = XReportState.Loading
        viewModelScope.launch {
            val report = buildReport(desk.report(), currency, cashier, clock)
            mutable.value = if (report.isEmpty) XReportState.Unavailable else XReportState.Loaded(report)
        }
    }
}

/**
 * [ClosingDesk] over the repository for one open session: every query takes the inputs the page maps from the session
 * row; a query the contract lacks or that cannot be read is a null part. The close runs online, or is saved and sent
 * when the Engine marks the operation offline-eligible.
 */
class RepositoryClosing(
    private val repository: TillRepository,
    private val scope: Scope,
    private val catalog: EngineApplicationCatalog,
    private val contract: TillContract,
    private val session: JSONObject,
    private val held: HeldDesk? = null,
) : ClosingDesk {
    override suspend fun preview(): ClosePreview =
        ClosePreview(
            expected = read(contract.expectedCash)?.firstOrNull(),
            held = held?.held()?.rows,
            salesCount = read(contract.shiftSummary)?.let(::paidSalesCount),
            counter = counter(),
        )

    override suspend fun report(): ReportRows {
        val shift = contract.shift
        return ReportRows(
            header = read(shift.header)?.firstOrNull(),
            closed = read(shift.closed)?.firstOrNull(),
            totals = read(contract.shiftSummary),
            sales = read(shift.sales)?.firstOrNull(),
            payouts = read(shift.payouts),
            methods = read(shift.methods),
            refunds = read(shift.refunds),
            expected = read(contract.expectedCash)?.firstOrNull(),
            counter = counter(),
        )
    }

    override suspend fun close(
        body: JSONObject,
        key: String,
    ): ExecuteResult {
        val operation = contract.operations.close?.operation ?: return ExecuteResult.NotPublished
        val offline = catalog.operations.firstOrNull { it.operationRef == operation.ref }?.offlineEligible == true
        if (!offline) return repository.execute(scope, catalog, operation, body, key)
        return queuedClose(operation, body, key)
    }

    /** The close saved on the device and sent: done when the Engine has it, its refusal, else not finished. */
    private suspend fun queuedClose(
        operation: OperationRef,
        body: JSONObject,
        key: String,
    ): ExecuteResult {
        if (repository.queue(scope, catalog, operation, body, key) == QueueResult.Rejected) {
            return ExecuteResult.NotPublished
        }
        val sent = runCatching { repository.sync(scope, catalog).error == null }.getOrDefault(false)
        val refusal = runCatching { repository.refusal(scope, key) }.getOrNull()
        return when {
            refusal != null -> ExecuteResult.Refused(KoraError("rejected", refusal))
            sent -> ExecuteResult.Completed(JSONObject())
            else -> ExecuteResult.NotFinished
        }
    }

    /** The rows of [query] for this session, or null when it is not published or cannot be read. */
    private suspend fun read(query: QueryRef?): List<JSONObject>? {
        if (query == null) return null
        val input = JSONObject()
        contract.saleContext.forEach { (name, field) ->
            if (name in query.inputs && !session.isNull(field)) input.put(name, session.get(field))
        }
        return (repository.load(scope, catalog, query, input) as? RowsLoad.Loaded)?.rows
    }

    /** The shown name of this till's counter: the label of the registers row the session row points at. */
    private suspend fun counter(): String? {
        val rows = read(contract.registers) ?: return null
        val fields = contract.saleContext.values
        val mine = fields.mapNotNull { session.textOrNull(it) }.toSet()
        val row = rows.firstOrNull { it.textOrNull("name") in mine } ?: return null
        val label =
            row.keys().asSequence().firstOrNull { field ->
                field != "name" && row.opt(field) is String && row.textOrNull(field) != null
            }
        return label?.let(row::optString)
    }
}
