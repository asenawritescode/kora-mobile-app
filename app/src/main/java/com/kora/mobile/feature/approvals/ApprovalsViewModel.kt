package com.kora.mobile.feature.approvals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.newIntentKey
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.requests.Answer
import com.kora.mobile.data.requests.ApprovalRequest
import com.kora.mobile.data.requests.RequestsRepository
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Why the list or the request could not be read. */
enum class LoadProblem { NeedsConnection, Failed, NoAccess }

/** Why an answer was not recorded. Nothing changed in any of them. */
enum class AnswerProblem { NeedsConnection, Changed, NotAllowed, Failed }

/** The answer just recorded, shown once as a toast. */
data class Answered(
    val answer: Answer,
    val title: String,
)

/** What the person can do on the list and on one request. */
class ApprovalsActions(
    val onApprove: (String) -> Unit = {},
    val onReject: (String) -> Unit = {},
    val onNote: (String) -> Unit = {},
    val onRejectConfirm: () -> Unit = {},
    val onRejectDismiss: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
)

/**
 * Sends answers one at a time. One intent key belongs to one exact answer, so a retry after a lost reply is recorded
 * once. Nothing is queued: an answer needs a connection.
 */
internal class DecisionDesk(
    private val repository: RequestsRepository,
    private val scope: Scope,
) {
    private val keys = mutableMapOf<String, String>()

    /** Null when the Engine recorded the answer, otherwise why not. */
    suspend fun send(
        request: ApprovalRequest,
        answer: Answer,
        comment: String,
    ): AnswerProblem? {
        val signature = "${request.id}|${request.revision}|${answer.wire}|$comment"
        val key = keys.getOrPut(signature) { newIntentKey() }
        val result = repository.respond(scope, request, answer, comment, key)
        if (result is RecordResult.Ok) keys.remove(signature)
        return when (result) {
            is RecordResult.Ok -> null
            RecordResult.Offline -> AnswerProblem.NeedsConnection
            RecordResult.Conflict, RecordResult.NotFound -> AnswerProblem.Changed
            is RecordResult.Refused -> AnswerProblem.NotAllowed
            else -> AnswerProblem.Failed
        }
    }
}

/** Everything the Approvals list shows. [now] is when the list was read, for "5 minutes ago". */
data class ApprovalsUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val requests: List<ApprovalRequest> = emptyList(),
    val more: Boolean = false,
    val now: Long = 0,
    val loadProblem: LoadProblem? = null,
    /** The request being answered right now. */
    val deciding: String? = null,
    /** The request whose reject sheet is open, and the note typed in it. */
    val rejecting: ApprovalRequest? = null,
    val note: String = "",
    val problem: AnswerProblem? = null,
    val done: Answered? = null,
)

/**
 * The approvals waiting for this person. Read on entering, on pull-to-refresh and when a notification arrives (never
 * on a timer). After an answer the list is read again.
 */
@Suppress("TooManyFunctions")
class ApprovalsViewModel internal constructor(
    private val repository: RequestsRepository,
    private val scope: Scope,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val mutable = MutableStateFlow(ApprovalsUiState())
    val state: StateFlow<ApprovalsUiState> = mutable.asStateFlow()
    private val desk = DecisionDesk(repository, scope)
    private var lastNotice: String? = null
    private var noticeSeen = false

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
        val request = pending(id, Answer.Approve) ?: return
        answer(request, Answer.Approve, "")
    }

    fun onReject(id: String) {
        val request = pending(id, Answer.Reject) ?: return
        mutable.update { it.copy(rejecting = request, note = "", problem = null) }
    }

    fun onNote(text: String) = mutable.update { it.copy(note = text) }

    fun onRejectDismiss() = mutable.update { if (it.deciding == null) it.copy(rejecting = null, note = "") else it }

    fun onRejectConfirm() {
        val current = mutable.value
        val request = current.rejecting ?: return
        if (current.deciding == null) answer(request, Answer.Reject, current.note.trim())
    }

    fun onMessageShown() = mutable.update { it.copy(done = null) }

    /** The request [id] when nothing is being answered and the Engine lets this person give [answer] to it. */
    private fun pending(
        id: String,
        answer: Answer,
    ): ApprovalRequest? {
        val current = mutable.value
        if (current.deciding != null) return null
        return current.requests.firstOrNull { it.id == id && answer in it.answerWith }
    }

    private fun answer(
        request: ApprovalRequest,
        answer: Answer,
        comment: String,
    ) {
        mutable.update { it.copy(deciding = request.id, problem = null) }
        viewModelScope.launch {
            val problem = desk.send(request, answer, comment)
            mutable.update {
                if (problem == null) {
                    it.copy(deciding = null, rejecting = null, note = "", done = Answered(answer, request.title))
                } else {
                    it.copy(
                        deciding = null,
                        problem = problem,
                        rejecting = it.rejecting.takeUnless { problem == AnswerProblem.Changed },
                    )
                }
            }
            if (problem == null || problem == AnswerProblem.Changed) read()
        }
    }

    private suspend fun read() {
        val result = repository.inbox(scope)
        val now = clock()
        mutable.update {
            when (result) {
                is RecordResult.Ok ->
                    it.copy(
                        loading = false,
                        refreshing = false,
                        loadProblem = null,
                        requests = result.value.items,
                        more = result.value.more,
                        now = now,
                    )
                else -> it.copy(loading = false, refreshing = false, loadProblem = result.asProblem())
            }
        }
    }
}

internal fun RecordResult<*>.asProblem(): LoadProblem =
    when (this) {
        RecordResult.Offline -> LoadProblem.NeedsConnection
        is RecordResult.Refused -> LoadProblem.NoAccess
        else -> LoadProblem.Failed
    }

/** Everything one request's page shows. */
data class ApprovalDetailUiState(
    val loading: Boolean = true,
    val request: ApprovalRequest? = null,
    val now: Long = 0,
    val loadProblem: LoadProblem? = null,
    val deciding: Boolean = false,
    val rejecting: Boolean = false,
    val note: String = "",
    val problem: AnswerProblem? = null,
    val done: Answered? = null,
)

/** One request: its details, and Approve and Reject while the Engine lets this person answer. */
class ApprovalDetailViewModel internal constructor(
    private val repository: RequestsRepository,
    private val scope: Scope,
    private val id: String,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val mutable = MutableStateFlow(ApprovalDetailUiState())
    val state: StateFlow<ApprovalDetailUiState> = mutable.asStateFlow()
    private val desk = DecisionDesk(repository, scope)

    fun onRefresh() {
        viewModelScope.launch { read() }
    }

    fun onApprove() {
        val request = askable(Answer.Approve) ?: return
        answer(request, Answer.Approve, "")
    }

    fun onReject() {
        if (askable(Answer.Reject) != null) mutable.update { it.copy(rejecting = true, note = "", problem = null) }
    }

    fun onNote(text: String) = mutable.update { it.copy(note = text) }

    fun onRejectDismiss() = mutable.update { if (it.deciding) it else it.copy(rejecting = false, note = "") }

    fun onRejectConfirm() {
        val request = askable(Answer.Reject) ?: return
        answer(request, Answer.Reject, mutable.value.note.trim())
    }

    fun onMessageShown() = mutable.update { it.copy(done = null) }

    private fun askable(answer: Answer): ApprovalRequest? {
        val current = mutable.value
        return current.request?.takeIf { !current.deciding && answer in it.answerWith }
    }

    private fun answer(
        request: ApprovalRequest,
        answer: Answer,
        comment: String,
    ) {
        mutable.update { it.copy(deciding = true, problem = null) }
        viewModelScope.launch {
            val problem = desk.send(request, answer, comment)
            mutable.update {
                if (problem == null) {
                    it.copy(deciding = false, rejecting = false, note = "", done = Answered(answer, request.title))
                } else {
                    it.copy(
                        deciding = false,
                        problem = problem,
                        rejecting = it.rejecting && problem != AnswerProblem.Changed,
                    )
                }
            }
            if (problem == null || problem == AnswerProblem.Changed) read()
        }
    }

    private suspend fun read() {
        val result = repository.get(scope, id)
        val now = clock()
        mutable.update {
            when (result) {
                is RecordResult.Ok -> it.copy(loading = false, request = result.value, loadProblem = null, now = now)
                RecordResult.NotFound -> it.copy(loading = false, request = null, loadProblem = LoadProblem.Failed)
                else -> it.copy(loading = false, loadProblem = result.asProblem())
            }
        }
    }
}
