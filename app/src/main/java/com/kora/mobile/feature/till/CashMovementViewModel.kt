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

/** What the cashier can do on the cash in and out step. */
class CashMovementActions(
    val onBack: () -> Unit,
    val onDirection: (Direction) -> Unit,
    val onAmount: (String) -> Unit,
    val onReason: (String) -> Unit,
    val onNote: (String) -> Unit,
    val onRecord: () -> Unit,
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
)

/**
 * Records cash in and out of the drawer. Each distinct input gets one intent key, kept until the Engine confirms
 * it, so a retry after a lost answer never moves cash twice; a changed input starts a new intent.
 */
class CashMovementViewModel(
    private val drawer: CashDrawer,
    private val options: List<CashOption>,
    private val currency: Currency,
) : ViewModel() {
    private val mutable = MutableStateFlow(blank(options.first()))
    val state: StateFlow<CashMovementUiState> = mutable.asStateFlow()
    private var attempt: Pair<String, String>? = null

    private fun blank(first: CashOption) =
        CashMovementUiState(
            currency = currency,
            directions = options.map { it.direction },
            direction = first.direction,
            reasons = first.movement.reasons,
            takesNote = NOTE in first.movement.operation.inputs,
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
                )
            }
        }
    }

    fun onAmount(text: String) = mutable.update { it.copy(amount = text, amountError = false, problem = null) }

    fun onReason(reason: String) = mutable.update { it.copy(reason = reason, reasonError = false, problem = null) }

    fun onNote(text: String) = mutable.update { it.copy(note = text, problem = null) }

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
        val signature = "${option.movement.operation.ref}|$body"
        if (attempt?.first != signature) attempt = signature to newIntentKey()
        val key = attempt?.second.orEmpty()
        mutable.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch { send(option, body, key, CashRecorded(option.direction, amount)) }
    }

    private suspend fun send(
        option: CashOption,
        body: JSONObject,
        key: String,
        recorded: CashRecorded,
    ) {
        val result = drawer.send(option.movement.operation, body, key)
        if (result is ExecuteResult.Completed) attempt = null
        mutable.update {
            when (result) {
                is ExecuteResult.Completed -> it.copy(busy = false, recorded = recorded)
                is ExecuteResult.Refused -> it.copy(busy = false, problem = CashProblem.Refused(result.error.message))
                ExecuteResult.NeedsConnection -> it.copy(busy = false, problem = CashProblem.NeedsConnection)
                ExecuteResult.NotFinished -> it.copy(busy = false, problem = CashProblem.NotConfirmed)
                ExecuteResult.NotPublished -> it.copy(busy = false, problem = CashProblem.Refused(""))
            }
        }
    }

    /** The screen showed the toast and left: the next visit starts with an empty form. */
    fun onRecordedShown() = mutable.update { blank(options.first { o -> o.direction == it.direction }) }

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
        if (form.takesNote && form.note.isNotBlank()) body.put(NOTE, form.note.trim())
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
