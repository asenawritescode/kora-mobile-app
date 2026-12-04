package com.kora.mobile.feature.till

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.data.newIntentKey
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.till.OperationRef
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.Clock

private const val NOTE = "note"

/** What the owner's answers run: [approve], and [decline] when it is published, each taking the request's name. */
class OwnerParts(
    val approve: OperationRef,
    val decline: OperationRef?,
    val movementField: String,
)

/** Why the list is not up to date. */
enum class ApprovalsLoadProblem { NeedsConnection, Failed }

/** The answer just given, shown once as a toast. */
data class DecisionDone(
    val approved: Boolean,
    val amount: Money,
)

/** What the owner or manager can do on the pay-out approvals page. */
class PayOutApprovalsActions(
    val onApprove: (String) -> Unit = {},
    val onDecline: (String) -> Unit = {},
    val onNote: (String) -> Unit = {},
    val onDeclineConfirm: () -> Unit = {},
    val onDeclineDismiss: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)

/** Everything the pay-out approvals page shows. */
data class PayOutApprovalsUiState(
    val currency: Currency,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val requests: List<WaitingPayOut> = emptyList(),
    val loadProblem: ApprovalsLoadProblem? = null,
    /** The request being answered right now. */
    val deciding: String? = null,
    /** True when the Engine publishes decline. */
    val canDecline: Boolean = false,
    /** The request whose decline sheet is open, and the note typed in it. */
    val declining: WaitingPayOut? = null,
    val note: String = "",
    val problem: CashProblem? = null,
    val done: DecisionDone? = null,
)

/**
 * The owner's list of pay-outs waiting for an answer. It is read on entering, on pull-to-refresh and when a
 * notification arrives (never on a timer). Approve and decline run online under one intent key per exact answer, so a
 * retry after a lost reply answers once; nothing is queued.
 */
@Suppress("TooManyFunctions")
class PayOutApprovalsViewModel(
    private val source: RequestsSource,
    private val drawer: CashDrawer,
    private val parts: OwnerParts,
    currency: Currency,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val mutable = MutableStateFlow(PayOutApprovalsUiState(currency, canDecline = parts.decline != null))
    val state: StateFlow<PayOutApprovalsUiState> = mutable.asStateFlow()
    private val keys = mutableMapOf<String, String>()
    private var lastNotice: String? = null
    private var noticeSeen = false

    /** Reads the waiting list: on entering the page and on pull-to-refresh. */
    fun onRefresh() {
        mutable.update { it.copy(refreshing = true) }
        viewModelScope.launch { read() }
    }

    /** The newest notification's id; a change after the first value means something arrived. */
    fun onNotice(latest: String?) {
        val changed = noticeSeen && latest != lastNotice
        noticeSeen = true
        lastNotice = latest
        if (changed) onRefresh()
    }

    fun onApprove(id: String) {
        val request = pending(id) ?: return
        answer(request, parts.approve, JSONObject().put(parts.movementField, id), approved = true)
    }

    fun onDecline(id: String) {
        if (parts.decline == null) return
        val request = pending(id) ?: return
        mutable.update { it.copy(declining = request, note = "", problem = null) }
    }

    fun onNote(text: String) = mutable.update { it.copy(note = text) }

    fun onDeclineDismiss() = mutable.update { if (it.deciding == null) it.copy(declining = null, note = "") else it }

    fun onDeclineConfirm() {
        val operation = parts.decline ?: return
        val current = mutable.value
        val request = current.declining ?: return
        if (current.deciding != null) return
        val body = JSONObject().put(parts.movementField, request.id)
        if (current.note.isNotBlank() && NOTE in operation.inputs) body.put(NOTE, current.note.trim())
        answer(request, operation, body, approved = false)
    }

    fun onMessageShown() = mutable.update { it.copy(done = null) }

    private fun pending(id: String): WaitingPayOut? {
        val current = mutable.value
        return if (current.deciding == null) current.requests.firstOrNull { it.id == id } else null
    }

    private fun answer(
        request: WaitingPayOut,
        operation: OperationRef,
        body: JSONObject,
        approved: Boolean,
    ) {
        val signature = "${operation.ref}|$body"
        val key = keys.getOrPut(signature) { newIntentKey() }
        mutable.update { it.copy(deciding = request.id, problem = null) }
        viewModelScope.launch {
            val result = drawer.send(operation, body, key)
            if (result is ExecuteResult.Completed) keys.remove(signature)
            mutable.update { it.after(result, request, approved) }
            if (result is ExecuteResult.Completed || result is ExecuteResult.Refused) read()
        }
    }

    private fun PayOutApprovalsUiState.after(
        result: ExecuteResult,
        request: WaitingPayOut,
        approved: Boolean,
    ): PayOutApprovalsUiState {
        val problem =
            when (result) {
                is ExecuteResult.Completed -> null
                is ExecuteResult.Refused -> CashProblem.Refused(result.error.message)
                ExecuteResult.NeedsConnection -> CashProblem.NeedsConnection
                ExecuteResult.NotFinished -> CashProblem.NotConfirmed
                ExecuteResult.NotPublished -> CashProblem.Refused("")
            }
        return if (problem == null) {
            copy(
                deciding = null,
                declining = null,
                note = "",
                requests = requests.filterNot { it.id == request.id },
                done = DecisionDone(approved, request.amount),
            )
        } else {
            copy(deciding = null, problem = problem)
        }
    }

    private suspend fun read() {
        val read = source.read()
        mutable.update {
            when (read) {
                is RequestsRead.Rows ->
                    it.copy(
                        loading = false,
                        refreshing = false,
                        loadProblem = null,
                        requests = read.rows.mapNotNull { row -> waitingPayOutOf(row, it.currency, clock) },
                    )
                RequestsRead.NeedsConnection ->
                    it.copy(loading = false, refreshing = false, loadProblem = ApprovalsLoadProblem.NeedsConnection)
                RequestsRead.Failed ->
                    it.copy(loading = false, refreshing = false, loadProblem = ApprovalsLoadProblem.Failed)
            }
        }
    }
}
