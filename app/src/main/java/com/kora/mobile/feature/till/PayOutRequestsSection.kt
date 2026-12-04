package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaBadge
import com.kora.mobile.design.components.ZanaBadgeTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.domain.Currency

/** The newest requests shown on the cash step; older ones are answered and out of the way. */
internal const val SHOWN_REQUESTS = 5

/**
 * The cashier's pay-out requests of this till, newest first: the amount and reason, where it stands, and the answer
 * (who approved or the reason it was declined). A waiting request has Cancel. Built from Zana's badge and button on
 * the till's card style; no board draws it.
 */
@Composable
internal fun PayOutRequestsSection(
    state: CashMovementUiState,
    onCancel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        Text(
            text = stringResource(R.string.payout_requests_title),
            style = ZanaTheme.type.subheading,
            color = ZanaTheme.colors.ink,
            modifier = Modifier.semantics { heading() },
        )
        state.requests.take(SHOWN_REQUESTS).forEach { request ->
            RequestCard(request, state.currency, state.cancelling == request.id, onCancel)
        }
    }
}

@Composable
private fun RequestCard(
    request: PayOutRequest,
    currency: Currency,
    cancelling: Boolean,
    onCancel: (String) -> Unit,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.card)
    val amount = request.amount.format(currency)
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
                style = ZanaTheme.type.bodyStrong,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            Text(text = amount, style = ZanaTheme.type.bodyStrong.tabular(), color = colors.ink)
        }
        statusLabel(request.status)?.let { ZanaBadge(text = stringResource(it), tone = statusTone(request.status)) }
        answerText(request)?.let { Text(text = it, style = ZanaTheme.type.compact, color = colors.ink2) }
        if (request.status == RequestStatus.Waiting) {
            ZanaButton(
                label = stringResource(R.string.payout_cancel),
                onClick = { onCancel(request.id) },
                variant = ZanaButtonVariant.Secondary,
                busy = cancelling,
                busyLabel = stringResource(R.string.payout_cancel_busy),
                fullWidth = true,
            )
        }
    }
}

@Composable
private fun answerText(request: PayOutRequest): String? {
    val by = request.decidedBy
    return when (request.status) {
        RequestStatus.Approved -> {
            val hint = stringResource(R.string.payout_approved_hint)
            if (by == null) hint else stringResource(R.string.payout_approved_by, by) + "\n" + hint
        }
        RequestStatus.Declined -> {
            val hint = stringResource(R.string.payout_declined_hint)
            val base = if (by == null) hint else stringResource(R.string.payout_declined_by, by) + "\n" + hint
            request.decisionNote?.let { "$it\n$base" } ?: base
        }
        else -> request.note
    }
}

private fun statusLabel(status: RequestStatus): Int? =
    when (status) {
        RequestStatus.Other -> null
        RequestStatus.Waiting -> R.string.payout_status_waiting
        RequestStatus.Approved -> R.string.payout_status_approved
        RequestStatus.Declined -> R.string.payout_status_declined
        RequestStatus.Cancelled -> R.string.payout_status_cancelled
    }

private fun statusTone(status: RequestStatus): ZanaBadgeTone =
    when (status) {
        RequestStatus.Waiting, RequestStatus.Other -> ZanaBadgeTone.Warning
        RequestStatus.Approved -> ZanaBadgeTone.Success
        RequestStatus.Declined -> ZanaBadgeTone.Danger
        RequestStatus.Cancelled -> ZanaBadgeTone.Neutral
    }
