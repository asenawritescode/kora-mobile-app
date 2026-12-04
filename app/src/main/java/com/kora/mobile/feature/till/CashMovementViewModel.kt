package com.kora.mobile.feature.till

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.data.TillRepository
import com.kora.mobile.data.newIntentKey
import com.kora.mobile.data.textOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.CashMovement
import com.kora.mobile.domain.till.Direction
import com.kora.mobile.domain.till.OperationRef
import com.kora.mobile.domain.till.TillOperations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.math.BigDecimal

private const val AMOUNT = "amount"
private const val REASON = "reason"
private const val NOTE = "note"
private const val DIRECTION = "direction"

/** One way to move cash that this till can do now: the published operation and the session row value it needs. */
data class CashOption(
    val direction: Direction,
    val movement: CashMovement,
    val session: String,
)

/**
 * The cash movements the Engine publishes for this user, in the order the board shows them (out, then in). An
 * operation whose session input the page does not map from the session row cannot be filled, so it is left out.
 * Empty means the till hides the menu item.
 */
fun cashOptions(
    operations: TillOperations,
    saleContext: Map<String, String>,
    session: JSONObject,
): List<CashOption> =
    listOfNotNull(
        optionOf(Direction.Out, operations.payOut, saleContext, session),
        optionOf(Direction.In, operations.payIn, saleContext, session),
    )

private fun optionOf(
    direction: Direction,
    movement: CashMovement?,
    saleContext: Map<String, String>,
    session: JSONObject,
): CashOption? {
    val value = movement?.let { saleContext[it.sessionField] }?.let(session::textOrNull)
    return if (movement != null && value != null) CashOption(direction, movement, value) else null
}

/** Sends one cash movement to the Engine. */
fun interface CashDrawer {
    suspend fun send(
        operation: OperationRef,
        body: JSONObject,
        key: String,
    ): ExecuteResult
}

/** [CashDrawer] over the repository: online only, through [TillRepository.execute]; nothing is queued. */
class RepositoryCashDrawer(
    private val repository: TillRepository,
    private val scope: Scope,
    private val catalog: EngineApplicationCatalog,
) : CashDrawer {
    override suspend fun send(
        operation: OperationRef,
        body: JSONObject,
        key: String,
    ): ExecuteResult = repository.execute(scope, catalog, operation, body, key)
}

/** Why a movement was not recorded. The cashier keeps the form and may try again. */
sealed interface CashProblem {
    /** The Engine refused it; [message] is the Engine's own words, empty when it sent none. */
    data class Refused(
        val message: String,
    ) : CashProblem

    /** The Engine could not be reached. Nothing was recorded. */
    data object NeedsConnection : CashProblem

    /** The Engine accepted it but has not finished; a retry under the same key is safe. */
    data object NotConfirmed : CashProblem
}

/** A movement the Engine recorded, for the toast. */
data class CashRecorded(
    val direction: Direction,
    val amount: Money,
)

/**
 * How a pay-out over the limit is asked for: the [ask] operation (a pay-out's inputs, no cash moves), the optional
 * [cancel] operation (it takes only the request) and where the cashier's requests and their answers are read.
 */
class ApprovalParts(
    val ask: CashOption,
    val cancel: OperationRef?,
    val requests: RequestsSource,
)

/** What the cashier can do on the cash in and out step. */
class CashMovementActions(
    val onBack: () -> Unit,
    val onDirection: (Direction) -> Unit,
    val onAmount: (String) -> Unit,
    val onReason: (String) -> Unit,
    val onNote: (String) -> Unit,
    val onRecord: () -> Unit,
    val onAsk: () -> Unit = {},
    val onCancelRequest: (String) -> Unit = {},
    val onRefresh: () -> Unit = {},
)

/** Everything the cash in and out step shows. */
data class CashMovementUiState(
    val currency: Currency,
    val directions: List<Direction>,
    val direction: Direction,
    val reasons: List<String>,
    val takesNote: Boolean,
    val reason: String? = null,
    val amount: String = "",
    val note: String = "",
    val amountError: Boolean = false,
    val reasonError: Boolean = false,
    val busy: Boolean = false,
    val problem: CashProblem? = null,
    val recorded: CashRecorded? = null,
    /** True only while the Engine's refusal of this pay-out can be answered by asking for approval. */
    val canAsk: Boolean = false,
    /** The cashier's pay-out requests of this till, newest first; empty when asking is not published. */
    val requests: List<PayOutRequest> = emptyList(),
    /** The request being cancelled right now. */
    val cancelling: String? = null,
    val refreshing: Boolean = false,
    /** Whether this user can pull the requests at all (the Engine publishes them). */
    val tracksRequests: Boolean = false,
)

/**
 * Records cash in and out of the drawer. Each distinct input gets one intent key, kept until the Engine confirms
 * it, so a retry after a lost answer never moves cash twice; a changed input starts a new intent. With [approval], a
 * pay-out the Engine refuses can be asked for instead, and the cashier's requests are read on entry, on refresh and
 * when a notification arrives (never on a timer).
 */
@Suppress("TooManyFunctions")
class CashMovementViewModel(
    private val drawer: CashDrawer,
    private val options: List<CashOption>,
    private val currency: Currency,
    private val approval: ApprovalParts? = null,
) : ViewModel() {
    private val mutable = MutableStateFlow(blank(options.first()))
    val state: StateFlow<CashMovementUiState> = mutable.asStateFlow()
    private val keys = mutableMapOf<String, String>()
    private var lastNotice: String? = null
    private var noticeSeen = false

    private fun blank(first: CashOption) =
        CashMovementUiState(
            currency = currency,
            directions = options.map { it.direction },
            direction = first.direction,
            reasons = first.movement.reasons,
            takesNote = NOTE in first.movement.operation.inputs,
            tracksRequests = approval != null,
        )

    fun onDirection(direction: Direction) {
        val option = options.firstOrNull { it.direction == direction } ?: return
        mutable.update {
            if (it.busy) {
                it
            } else {
                it.copy(
                    direction = direction,
                    reasons = option.movement.reasons,
                    takesNote = NOTE in option.movement.operation.inputs,
                    reason = null,
                    reasonError = false,
                    problem = null,
                    canAsk = false,
                )
            }
        }
    }

    fun onAmount(text: String) =
        mutable.update { it.copy(amount = text, amountError = false, problem = null, canAsk = false) }

    fun onReason(reason: String) =
        mutable.update { it.copy(reason = reason, reasonError = false, problem = null, canAsk = false) }

    fun onNote(text: String) = mutable.update { it.copy(note = text, problem = null, canAsk = false) }

    fun onRecord() {
        val form = mutable.value
        if (form.busy) return
        val amount = currency.minorUnits(form.amount)?.takeIf { it.minor > 0 }
        val reason = form.reason
        if (amount == null || reason == null) {
            mutable.update { it.copy(amountError = amount == null, reasonError = reason == null) }
            return
        }
        val option = options.first { it.direction == form.direction }
        val body = bodyOf(option, form, reason)
        val key = keyOf("${option.movement.operation.ref}|$body")
        mutable.update { it.copy(busy = true, problem = null, canAsk = false) }
        viewModelScope.launch { send(option, body, key, CashRecorded(option.direction, amount)) }
    }

    /** Asks for approval of the pay-out in the form: the same amount, reason and note the Engine just refused. */
    fun onAsk() {
        val parts = approval ?: return
        val form = mutable.value
        val reason = form.reason
        if (form.busy || reason == null || currency.minorUnits(form.amount)?.takeIf { it.minor > 0 } == null) return
        val body = bodyOf(parts.ask, form, reason)
        val operation = parts.ask.movement.operation
        val key = keyOf("${operation.ref}|$body")
        mutable.update { it.copy(busy = true, problem = null, canAsk = false) }
        viewModelScope.launch {
            val result = drawer.send(operation, body, key)
            if (result is ExecuteResult.Completed) keys.remove("${operation.ref}|$body")
            mutable.update {
                val problem = problemOf(result)
                if (problem == null) {
                    it.copy(busy = false, amount = "", reason = null, note = "", problem = null)
                } else {
                    it.copy(busy = false, problem = problem)
                }
            }
            if (result is ExecuteResult.Completed) readRequests()
        }
    }

    /** Withdraws the request [id] while it is still waiting; the Engine's own answer decides the result. */
    fun onCancelRequest(id: String) {
        val operation = approval?.cancel ?: return
        val field = operation.inputs.keys.singleOrNull() ?: return
        if (mutable.value.cancelling != null || mutable.value.busy) return
        val body = JSONObject().put(field, id)
        val key = keyOf("${operation.ref}|$body")
        mutable.update { it.copy(cancelling = id, problem = null) }
        viewModelScope.launch {
            val result = drawer.send(operation, body, key)
            if (result is ExecuteResult.Completed) keys.remove("${operation.ref}|$body")
            mutable.update { it.copy(cancelling = null, problem = problemOf(result)) }
            readRequests()
        }
    }

    /** Reads the requests again: on entering the screen and on pull-to-refresh. */
    fun onRefresh() {
        if (approval == null) return
        mutable.update { it.copy(refreshing = true) }
        viewModelScope.launch { readRequests() }
    }

    /**
     * The newest notification's id, as the feed shows it. The first value is the starting point; a different one
     * later means something arrived, so the requests are read again.
     */
    fun onNotice(latest: String?) {
        val changed = noticeSeen && latest != lastNotice
        noticeSeen = true
        lastNotice = latest
        if (changed) onRefresh()
    }

    private suspend fun readRequests() {
        val source = approval?.requests ?: return
        val read = source.read()
        mutable.update {
            when (read) {
                is RequestsRead.Rows -> {
                    val requests = read.rows.mapNotNull { row -> payOutRequestOf(row, currency) }
                    it.copy(refreshing = false, requests = requests)
                }
                RequestsRead.NeedsConnection,
                RequestsRead.Failed,
                -> it.copy(refreshing = false)
            }
        }
    }

    private fun keyOf(signature: String): String = keys.getOrPut(signature) { newIntentKey() }

    private suspend fun send(
        option: CashOption,
        body: JSONObject,
        key: String,
        recorded: CashRecorded,
    ) {
        val result = drawer.send(option.movement.operation, body, key)
        if (result is ExecuteResult.Completed) keys.remove("${option.movement.operation.ref}|$body")
        mutable.update {
            val problem = problemOf(result)
            when {
                problem == null -> it.copy(busy = false, recorded = recorded)
                else -> it.copy(busy = false, problem = problem, canAsk = canAsk(option, problem))
            }
        }
    }

    private fun canAsk(
        option: CashOption,
        problem: CashProblem,
    ) = approval != null && option.direction == Direction.Out && problem is CashProblem.Refused

    private fun problemOf(result: ExecuteResult): CashProblem? =
        when (result) {
            is ExecuteResult.Completed -> null
            is ExecuteResult.Refused -> CashProblem.Refused(result.error.message)
            ExecuteResult.NeedsConnection -> CashProblem.NeedsConnection
            ExecuteResult.NotFinished -> CashProblem.NotConfirmed
            ExecuteResult.NotPublished -> CashProblem.Refused("")
        }

    /** The screen showed the toast and left: the next visit starts with an empty form. */
    fun onRecordedShown() =
        mutable.update { blank(options.first { o -> o.direction == it.direction }).copy(requests = it.requests) }

    private fun bodyOf(
        option: CashOption,
        form: CashMovementUiState,
        reason: String,
    ): JSONObject {
        val movement = option.movement
        val body = JSONObject()
        body.put(movement.sessionField, option.session)
        body.put(AMOUNT, amountValue(movement.amountType, form.amount))
        body.put(REASON, reason)
        if (NOTE in movement.operation.inputs && form.note.isNotBlank()) body.put(NOTE, form.note.trim())
        if (movement.takesDirection) body.put(DIRECTION, directionWord(movement, option.direction))
        return body
    }
}

/** The amount as the operation's schema types it: text, or a number. */
internal fun amountValue(
    type: String?,
    text: String,
): Any {
    val amount = text.toBigDecimalOrNull() ?: BigDecimal.ZERO
    return when {
        type == "string" -> amount.toPlainString()
        amount.stripTrailingZeros().scale() <= 0 -> amount.toLong()
        else -> amount.toDouble()
    }
}

/** The value of the direction input for [direction]: the schema's own word for it, else "In" or "Out". */
private fun directionWord(
    movement: CashMovement,
    direction: Direction,
): String {
    val input = movement.operation.inputs[DIRECTION]
    val listed = input?.options.orEmpty()
    return listed.firstOrNull { it.equals(direction.name, ignoreCase = true) } ?: direction.name
}
