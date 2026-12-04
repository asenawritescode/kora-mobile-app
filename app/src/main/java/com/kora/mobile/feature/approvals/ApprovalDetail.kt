package com.kora.mobile.feature.approvals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.data.requests.Answer
import com.kora.mobile.data.requests.ApprovalRequest
import com.kora.mobile.design.components.ZanaBadge
import com.kora.mobile.design.components.ZanaBadgeTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaSkeleton
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.frame.relativeTime

/**
 * One request in full: title, status, who asked and when, the whole message, and Reject and Approve while the Engine
 * lets this person answer. Stateless.
 */
@Composable
fun ApprovalDetail(
    state: ApprovalDetailUiState,
    actions: ApprovalsActions,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val request = state.request
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(ZanaTheme.colors.surface)
                .verticalScroll(rememberScrollState())
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        if (state.loading) {
            ZanaSkeleton(
                label = stringResource(R.string.approvals_loading),
                modifier = Modifier.fillMaxWidth().height(ZanaSize.touch * 3),
                animated = animated,
            )
        }
        state.loadProblem?.let { problem ->
            LoadNote(problem)
            ZanaButton(
                label = stringResource(R.string.approvals_retry),
                onClick = actions.onRefresh,
                variant = ZanaButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (request != null) DetailCard(request, state, actions)
    }
    if (state.rejecting && request != null) {
        RejectSheet(request.title, state.note, state.deciding, state.problem, actions)
    }
}

@Composable
private fun DetailCard(
    request: ApprovalRequest,
    state: ApprovalDetailUiState,
    actions: ApprovalsActions,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.card)
    if (!state.rejecting) state.problem?.let { AnswerNote(it) }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.paper, shape)
                .border(ZanaBorder.hairline, colors.line, shape)
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        StatusBadge(request)
        Text(text = request.title, style = ZanaTheme.type.subheading, color = colors.ink)
        askedLine(request, state.now)?.let { Text(text = it, style = ZanaTheme.type.small, color = colors.ink3) }
        request.dueAt?.let {
            val due = relativeTime(it, state.now).replaceFirstChar(Char::lowercaseChar)
            Text(
                text = stringResource(R.string.approvals_due, due),
                style = ZanaTheme.type.small,
                color = colors.ink3,
            )
        }
        Text(
            text = request.message.ifEmpty { stringResource(R.string.approvals_no_message) },
            style = ZanaTheme.type.body,
            color = colors.ink2,
        )
        if (request.canDecide) {
            DetailButtons(request, state, actions)
        }
    }
}

@Composable
private fun DetailButtons(
    request: ApprovalRequest,
    state: ApprovalDetailUiState,
    actions: ApprovalsActions,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s), modifier = Modifier.padding(top = ZanaSpace.s)) {
        if (Answer.Reject in request.answerWith) {
            ZanaButton(
                label = stringResource(R.string.approvals_reject),
                onClick = { actions.onReject(request.id) },
                variant = ZanaButtonVariant.Secondary,
                enabled = !state.deciding,
                modifier = Modifier.weight(1f),
            )
        }
        if (Answer.Approve in request.answerWith) {
            ZanaButton(
                label = stringResource(R.string.approvals_approve),
                onClick = { actions.onApprove(request.id) },
                busy = state.deciding && !state.rejecting,
                busyLabel = stringResource(R.string.approvals_approve_busy),
                enabled = !state.deciding,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatusBadge(request: ApprovalRequest) {
    val approved = request.status == "resolved" && request.outcome == "approved"
    val rejected = request.status == "resolved" && request.outcome == "rejected"
    val (label, tone) =
        when {
            request.status == "pending" -> R.string.approvals_status_pending to ZanaBadgeTone.Info
            approved -> R.string.approvals_status_approved to ZanaBadgeTone.Success
            rejected -> R.string.approvals_status_rejected to ZanaBadgeTone.Danger
            request.status == "resolved" -> R.string.approvals_status_resolved to ZanaBadgeTone.Neutral
            request.status == "cancelled" -> R.string.approvals_status_cancelled to ZanaBadgeTone.Neutral
            request.status == "expired" -> R.string.approvals_status_expired to ZanaBadgeTone.Warning
            request.status == "stale" -> R.string.approvals_status_stale to ZanaBadgeTone.Warning
            else -> R.string.approvals_status_other to ZanaBadgeTone.Neutral
        }
    ZanaBadge(text = stringResource(label), tone = tone)
}
