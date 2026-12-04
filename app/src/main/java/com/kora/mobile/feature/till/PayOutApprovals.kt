package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.components.ZanaSheet
import com.kora.mobile.design.components.ZanaSheetAction
import com.kora.mobile.design.components.ZanaTextField
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular

/**
 * The owner's and manager's page of pay-outs waiting for an answer: one card per request with the amount, the reason,
 * who asked, at which register and how long ago, then Decline and Approve. Decline opens a sheet with an optional note.
 * Built from Zana's button, alert and sheet on the till's card style; no board draws it. Stateless.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayOutApprovals(
    state: PayOutApprovalsUiState,
    actions: PayOutApprovalsActions,
    modifier: Modifier = Modifier,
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
            item { Header(state.requests.size) }
            state.loadProblem?.let { item { LoadNote(it) } }
            if (state.declining == null) state.problem?.let { item { AnswerProblem(it) } }
            if (state.requests.isEmpty() && !state.loading && state.loadProblem == null) item { Empty() }
            items(state.requests, key = { it.id }) { Card(it, state, actions) }
        }
    }
    state.declining?.let { DeclineSheet(it, state, actions) }
}

/** The frame's top bar names the page; this line counts what waits. */
@Composable
private fun Header(count: Int) {
    if (count > 0) {
        Text(
            text = stringResource(R.string.payout_page_count, count),
            style = ZanaTheme.type.small,
            color = ZanaTheme.colors.ink3,
        )
    }
}

@Composable
private fun Empty() {
    Text(
        text = stringResource(R.string.payout_page_empty),
        style = ZanaTheme.type.body,
        color = ZanaTheme.colors.ink2,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = ZanaSpace.xl),
    )
}

@Composable
private fun LoadNote(problem: ApprovalsLoadProblem) {
    val offline = problem == ApprovalsLoadProblem.NeedsConnection
    val title = if (offline) R.string.payout_page_offline_title else R.string.payout_page_unavailable_title
    val text = if (offline) R.string.payout_page_offline_text else R.string.payout_page_unavailable_text
    ZanaAlert(
        title = stringResource(title),
        message = stringResource(text),
        tone = if (offline) ZanaAlertTone.Warning else ZanaAlertTone.Danger,
    )
}

@Composable
private fun AnswerProblem(problem: CashProblem) {
    val (title, text, tone) =
        when (problem) {
            is CashProblem.Refused ->
                Triple(
                    R.string.payout_page_refused_title,
                    problem.message.ifBlank { stringResource(R.string.payout_page_refused_fallback) },
                    ZanaAlertTone.Danger,
                )
            CashProblem.NeedsConnection ->
                Triple(
                    R.string.payout_page_offline_title,
                    stringResource(R.string.payout_page_offline_text),
                    ZanaAlertTone.Warning,
                )
            CashProblem.NotConfirmed ->
                Triple(
                    R.string.payout_page_unconfirmed_title,
                    stringResource(R.string.payout_page_unconfirmed_text),
                    ZanaAlertTone.Warning,
                )
        }
    ZanaAlert(title = stringResource(title), message = text, tone = tone, announce = true)
}

@Composable
private fun Card(
    request: WaitingPayOut,
    state: PayOutApprovalsUiState,
    actions: PayOutApprovalsActions,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.card)
    val amount = request.amount.format(state.currency)
    val busy = state.deciding == request.id
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.paper, shape)
                .border(ZanaBorder.hairline, colors.line, shape)
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = request.reason,
                style = ZanaTheme.type.subheading,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            Text(text = amount, style = ZanaTheme.type.subheading.tabular(), color = colors.ink)
        }
        meta(request)?.let { Text(text = it, style = ZanaTheme.type.small, color = colors.ink3) }
        request.note?.let { Text(text = it, style = ZanaTheme.type.compact, color = colors.ink2) }
        Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
            if (state.canDecline) {
                val decline = stringResource(R.string.payout_decline_description, amount)
                ZanaButton(
                    label = stringResource(R.string.payout_decline),
                    onClick = { actions.onDecline(request.id) },
                    variant = ZanaButtonVariant.Secondary,
                    enabled = state.deciding == null,
                    modifier = Modifier.weight(1f).semantics { contentDescription = decline },
                )
            }
            val approve = stringResource(R.string.payout_approve_description, amount)
            ZanaButton(
                label = stringResource(R.string.payout_approve),
                onClick = { actions.onApprove(request.id) },
                busy = busy && state.declining == null,
                busyLabel = stringResource(R.string.payout_approve_busy),
                enabled = state.deciding == null,
                modifier = Modifier.weight(1f).semantics { contentDescription = approve },
            )
        }
    }
}

/** "Joseph K. · Counter 1 · 5 minutes ago": the parts the row has, in that order. */
@Composable
private fun meta(request: WaitingPayOut): String? {
    val waited = request.waitedMinutes
    val age =
        when {
            waited == null -> null
            waited < 1 -> stringResource(R.string.payout_row_waited_now)
            else -> pluralStringResource(R.plurals.payout_row_waited, waited.toInt(), waited.toInt())
        }
    return listOfNotNull(request.cashier, request.register, age).takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeclineSheet(
    request: WaitingPayOut,
    state: PayOutApprovalsUiState,
    actions: PayOutApprovalsActions,
) {
    ZanaSheet(
        title = stringResource(R.string.payout_decline_title, request.amount.format(state.currency)),
        closeLabel = stringResource(R.string.payout_decline_close),
        onDismiss = actions.onDeclineDismiss,
        action =
            ZanaSheetAction(
                label =
                    stringResource(
                        if (state.deciding == null) R.string.payout_decline_confirm else R.string.payout_decline_busy,
                    ),
                onClick = actions.onDeclineConfirm,
                enabled = state.deciding == null,
            ),
    ) {
        DeclineBody(state, actions)
    }
}

/** What the decline sheet holds: the Engine's refusal if there was one, and the optional note. */
@Composable
internal fun DeclineBody(
    state: PayOutApprovalsUiState,
    actions: PayOutApprovalsActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.m)) {
        state.problem?.let { AnswerProblem(it) }
        ZanaTextField(
            value = state.note,
            onValueChange = actions.onNote,
            label = stringResource(R.string.payout_decline_note),
            marker = ZanaFieldMarker.Optional,
            placeholder = stringResource(R.string.payout_decline_note_hint),
            enabled = state.deciding == null,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
