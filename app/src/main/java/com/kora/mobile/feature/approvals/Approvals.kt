package com.kora.mobile.feature.approvals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.kora.mobile.R
import com.kora.mobile.data.requests.Answer
import com.kora.mobile.data.requests.ApprovalRequest
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaEmptyKind
import com.kora.mobile.design.components.ZanaEmptyState
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.components.ZanaSheet
import com.kora.mobile.design.components.ZanaSheetAction
import com.kora.mobile.design.components.ZanaSkeleton
import com.kora.mobile.design.components.ZanaTextField
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.frame.relativeTime

private const val MESSAGE_LINES = 3

/**
 * The approvals waiting for this person: one card per request with its title, who asked, when, the first lines of its
 * message, and Reject and Approve when the Engine lets this person answer. Tapping a card opens the request. Built
 * from Zana's button, alert, badge and sheet on the pay-out approvals card style. Stateless.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Approvals(
    state: ApprovalsUiState,
    actions: ApprovalsActions,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = actions.onRefresh,
        modifier = modifier.fillMaxSize().background(ZanaTheme.colors.surface),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(ZanaSpace.l),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
        ) {
            if (state.loading) items(LOADING_ROWS) { LoadingRow(animated) }
            state.loadProblem?.let { item { LoadNote(it) } }
            if (state.requests.isNotEmpty()) item { Count(state) }
            if (state.rejecting == null) state.problem?.let { item { AnswerNote(it) } }
            val empty = state.requests.isEmpty() && !state.loading && state.loadProblem == null
            if (empty) item { Empty(actions.onRefresh) }
            items(state.requests, key = { it.id }) { RequestCard(it, state, actions) }
        }
    }
    state.rejecting?.let { request ->
        RejectSheet(request.title, state.note, state.deciding != null, state.problem, actions)
    }
}

private const val LOADING_ROWS = 3

@Composable
private fun LoadingRow(animated: Boolean) {
    ZanaSkeleton(
        label = stringResource(R.string.approvals_loading),
        modifier = Modifier.fillMaxWidth().height(ZanaSize.touch * 2),
        animated = animated,
    )
}

@Composable
private fun Count(state: ApprovalsUiState) {
    val count = state.requests.size
    Text(
        text = stringResource(if (state.more) R.string.approvals_count_more else R.string.approvals_count, count),
        style = ZanaTheme.type.small,
        color = ZanaTheme.colors.ink3,
    )
}

@Composable
private fun Empty(onRefresh: () -> Unit) {
    ZanaEmptyState(
        kind = ZanaEmptyKind.NoResults,
        title = stringResource(R.string.approvals_empty_title),
        text = stringResource(R.string.approvals_empty_text),
        actionLabel = stringResource(R.string.approvals_retry),
        onAction = onRefresh,
    )
}

@Composable
private fun RequestCard(
    request: ApprovalRequest,
    state: ApprovalsUiState,
    actions: ApprovalsActions,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.card)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.paper, shape)
                .border(ZanaBorder.hairline, colors.line, shape)
                .clickable(role = Role.Button) { actions.onOpen(request.id) }
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        Text(text = request.title, style = ZanaTheme.type.subheading, color = colors.ink)
        askedLine(request, state.now)?.let { Text(text = it, style = ZanaTheme.type.small, color = colors.ink3) }
        if (request.message.isNotEmpty()) {
            Text(
                text = request.message,
                style = ZanaTheme.type.compact,
                color = colors.ink2,
                maxLines = MESSAGE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (request.canDecide) {
            val busy = state.deciding == request.id
            DecisionRow(request, busy = busy, locked = state.deciding != null, actions = actions)
        }
    }
}

@Composable
private fun DecisionRow(
    request: ApprovalRequest,
    busy: Boolean,
    locked: Boolean,
    actions: ApprovalsActions,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        if (Answer.Reject in request.answerWith) {
            val reject = stringResource(R.string.approvals_reject_description, request.title)
            ZanaButton(
                label = stringResource(R.string.approvals_reject),
                onClick = { actions.onReject(request.id) },
                variant = ZanaButtonVariant.Secondary,
                enabled = !locked,
                modifier = Modifier.weight(1f).semantics { contentDescription = reject },
            )
        }
        if (Answer.Approve in request.answerWith) {
            val approve = stringResource(R.string.approvals_approve_description, request.title)
            ZanaButton(
                label = stringResource(R.string.approvals_approve),
                onClick = { actions.onApprove(request.id) },
                busy = busy,
                busyLabel = stringResource(R.string.approvals_approve_busy),
                enabled = !locked,
                modifier = Modifier.weight(1f).semantics { contentDescription = approve },
            )
        }
    }
}

/** "Asked by Joseph K. · 5 minutes ago": the parts the request has. */
@Composable
internal fun askedLine(
    request: ApprovalRequest,
    now: Long,
): String? {
    val who = request.requester.takeIf(String::isNotBlank)?.let { stringResource(R.string.approvals_asked_by, it) }
    val age = request.createdAt?.let { relativeTime(it, now) }
    return listOfNotNull(who, age).takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

/** The sheet that takes the optional reason of a rejection. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RejectSheet(
    title: String,
    note: String,
    deciding: Boolean,
    problem: AnswerProblem?,
    actions: ApprovalsActions,
) {
    ZanaSheet(
        title = stringResource(R.string.approvals_reject_title, title),
        closeLabel = stringResource(R.string.approvals_reject_close),
        onDismiss = actions.onRejectDismiss,
        action =
            ZanaSheetAction(
                label =
                    stringResource(
                        if (deciding) R.string.approvals_reject_busy else R.string.approvals_reject_confirm,
                    ),
                onClick = actions.onRejectConfirm,
                enabled = !deciding,
            ),
    ) {
        RejectBody(note, deciding, problem, actions)
    }
}

/** What the reject sheet holds: the Engine's refusal if there was one, and the optional reason. */
@Composable
internal fun RejectBody(
    note: String,
    deciding: Boolean,
    problem: AnswerProblem?,
    actions: ApprovalsActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.m)) {
        problem?.let { AnswerNote(it) }
        ZanaTextField(
            value = note,
            onValueChange = actions.onNote,
            label = stringResource(R.string.approvals_reject_note),
            marker = ZanaFieldMarker.Optional,
            placeholder = stringResource(R.string.approvals_reject_note_hint),
            enabled = !deciding,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
