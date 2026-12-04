package com.kora.mobile.feature.askzana

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.AskApproval
import com.kora.mobile.data.AskContext
import com.kora.mobile.data.AskMessage
import com.kora.mobile.data.AskProblem
import com.kora.mobile.data.AskZanaSource
import com.kora.mobile.data.askProblemOf
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How the transcript read went. */
enum class AskLoad { Loading, Ready, Failed }

/** Everything the chat sheet shows. [sending] is the turn waiting for the Engine; [draft] is the typed text. */
data class AskZanaUiState(
    val load: AskLoad = AskLoad.Loading,
    val loadError: String? = null,
    val messages: List<AskMessage> = emptyList(),
    val draft: String = "",
    val sending: String? = null,
    val problem: AskProblem? = null,
    val done: String? = null,
    val approvals: List<AskApproval> = emptyList(),
    val approving: String? = null,
    val approvalError: String? = null,
)

/**
 * One conversation: the transcript for [context], new turns, and the tool confirmations waiting for an answer. The
 * Engine keeps the history; this holds only what is on screen. A failed turn gives the typed text back.
 */
class AskZanaViewModel(
    private val source: AskZanaSource,
    private val scope: Scope,
    private val context: AskContext,
) : ViewModel() {
    private val mutable = MutableStateFlow(AskZanaUiState())
    val state: StateFlow<AskZanaUiState> = mutable.asStateFlow()
    private val dismissed = mutableSetOf<String>()

    fun onOpen() {
        viewModelScope.launch {
            mutable.update { it.copy(load = if (it.messages.isEmpty()) AskLoad.Loading else it.load, loadError = null) }
            try {
                val messages = source.transcript(scope, context)
                mutable.update { it.copy(load = AskLoad.Ready, messages = messages) }
            } catch (error: KoraError) {
                mutable.update { it.copy(load = AskLoad.Failed, loadError = error.message) }
            }
            refreshApprovals()
        }
    }

    fun onDraft(text: String) = mutable.update { it.copy(draft = text) }

    fun onSend() {
        val current = mutable.value
        val text = current.draft.trim()
        if (text.isEmpty() || current.sending != null) return
        mutable.update { it.copy(draft = "", sending = text, problem = null, done = null) }
        viewModelScope.launch {
            try {
                val reply = source.send(scope, text, context)
                mutable.update {
                    it.copy(
                        messages = it.messages + AskMessage(true, text) + AskMessage(false, reply.text),
                        sending = null,
                        done = reply.action,
                    )
                }
                refreshApprovals()
            } catch (error: KoraError) {
                mutable.update {
                    it.copy(sending = null, problem = askProblemOf(error), draft = it.draft.ifBlank { text })
                }
            }
        }
    }

    fun onApprove(id: String) {
        if (mutable.value.approving != null) return
        mutable.update { it.copy(approving = id, approvalError = null) }
        viewModelScope.launch {
            try {
                source.approve(scope, id)
                mutable.update { it.copy(approving = null) }
                refreshApprovals()
            } catch (error: KoraError) {
                mutable.update { it.copy(approving = null, approvalError = error.message) }
            }
        }
    }

    /** Cancel: the Engine has no way to refuse an approval, so nothing is granted and the card leaves this screen. */
    fun onCancel(id: String) {
        dismissed += id
        mutable.update { it.copy(approvals = it.approvals.filterNot { approval -> approval.id == id }) }
    }

    private suspend fun refreshApprovals() {
        try {
            val waiting = source.approvals(scope).filterNot { it.id in dismissed }
            mutable.update { it.copy(approvals = waiting) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: KoraError) {
            // The list is a courtesy; a failed read keeps what is shown.
        }
    }
}
