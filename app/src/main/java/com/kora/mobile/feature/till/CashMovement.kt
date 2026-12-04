package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaChip
import com.kora.mobile.design.components.ZanaFieldLabel
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.components.ZanaMoneyField
import com.kora.mobile.design.components.ZanaSegmented
import com.kora.mobile.design.components.ZanaTextField
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.till.Direction

/**
 * The cash in and out step: pay out or pay in, the amount, a reason from the Engine's list for that direction, an
 * optional note, one button. A refusal shows the Engine's own message. Stateless.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashMovement(
    state: CashMovementUiState,
    actions: CashMovementActions,
    modifier: Modifier = Modifier,
) {
    if (state.tracksRequests) {
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = actions.onRefresh,
            modifier = modifier.fillMaxSize(),
        ) {
            CashMovementColumn(state, actions)
        }
    } else {
        Box(modifier.fillMaxSize()) { CashMovementColumn(state, actions) }
    }
}

@Composable
private fun CashMovementColumn(
    state: CashMovementUiState,
    actions: CashMovementActions,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(ZanaTheme.colors.surface)
                .verticalScroll(rememberScrollState())
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.l),
    ) {
        BackRow(actions.onBack)
        if (state.requests.isNotEmpty()) PayOutRequestsSection(state, actions.onCancelRequest)
        FormCard(state, actions)
        state.problem?.let { Problem(it) }
        if (state.canAsk) {
            ZanaButton(
                label = stringResource(R.string.payout_ask),
                onClick = actions.onAsk,
                variant = ZanaButtonVariant.Secondary,
                busy = state.busy,
                busyLabel = stringResource(R.string.payout_ask_busy),
                fullWidth = true,
            )
        }
        ZanaButton(
            label = recordLabel(state),
            onClick = actions.onRecord,
            fullWidth = true,
            busy = state.busy,
            busyLabel = stringResource(R.string.till_cash_busy),
        )
    }
}

@Composable
private fun BackRow(onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        TillTouch(
            onClick = onBack,
            description = stringResource(R.string.till_cash_back),
            radius = ZanaRadius.md,
        ) {
            Glyph(Icons.AutoMirrored.Filled.KeyboardArrowLeft)
        }
        Text(
            text = stringResource(R.string.till_cash_title),
            style = ZanaTheme.type.title,
            color = ZanaTheme.colors.ink,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun FormCard(
    state: CashMovementUiState,
    actions: CashMovementActions,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.card)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.paper, shape)
                .border(ZanaBorder.hairline, colors.line, shape)
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        if (state.directions.size > 1) DirectionSwitch(state, actions.onDirection)
        ZanaMoneyField(
            value = state.amount,
            onValueChange = actions.onAmount,
            label = stringResource(R.string.till_cash_amount),
            currency = state.currency,
            marker = ZanaFieldMarker.Required,
            error = if (state.amountError) stringResource(R.string.till_cash_amount_error) else null,
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
        )
        Reasons(state, actions.onReason)
        if (state.takesNote) {
            ZanaTextField(
                value = state.note,
                onValueChange = actions.onNote,
                label = stringResource(R.string.till_cash_note),
                marker = ZanaFieldMarker.Optional,
                placeholder = stringResource(R.string.till_cash_note_hint),
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DirectionSwitch(
    state: CashMovementUiState,
    onDirection: (Direction) -> Unit,
) {
    val labels = state.directions.map { stringResource(directionLabel(it)) }
    ZanaSegmented(
        options = labels,
        selectedIndex = state.directions.indexOf(state.direction),
        onSelect = { onDirection(state.directions[it]) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Reasons(
    state: CashMovementUiState,
    onReason: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
        ZanaFieldLabel(stringResource(R.string.till_cash_reason), marker = ZanaFieldMarker.Required)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
            state.reasons.forEach { reason ->
                ZanaChip(
                    label = reason,
                    selected = reason == state.reason,
                    onClick = { onReason(reason) },
                    modifier = Modifier.semantics { role = Role.RadioButton },
                )
            }
        }
        if (state.reasonError) {
            Text(
                text = stringResource(R.string.till_cash_reason_error),
                style = ZanaTheme.type.small,
                color = ZanaTheme.colors.redInk,
            )
        }
    }
}

@Composable
private fun Problem(problem: CashProblem) {
    val refusal = (problem as? CashProblem.Refused)?.message?.takeIf { it.isNotBlank() }
    val (title, text, tone) =
        when (problem) {
            is CashProblem.Refused ->
                Triple(
                    R.string.till_cash_refused_title,
                    refusal ?: stringResource(R.string.till_cash_refused_fallback),
                    ZanaAlertTone.Danger,
                )
            CashProblem.NeedsConnection ->
                Triple(
                    R.string.till_cash_offline_title,
                    stringResource(R.string.till_cash_offline_text),
                    ZanaAlertTone.Warning,
                )
            CashProblem.NotConfirmed ->
                Triple(
                    R.string.till_cash_unconfirmed_title,
                    stringResource(R.string.till_cash_unconfirmed_text),
                    ZanaAlertTone.Warning,
                )
        }
    ZanaAlert(title = stringResource(title), message = text, tone = tone, announce = true)
}

/** The button names the amount once a valid one is typed ("Record pay-out of 500"); the plain label before. */
@Composable
private fun recordLabel(state: CashMovementUiState): String {
    val out = state.direction == Direction.Out
    val amount = state.currency.minorUnits(state.amount)?.takeIf { it.minor > 0 }
    return when {
        amount == null -> stringResource(if (out) R.string.till_cash_record_out else R.string.till_cash_record_in)
        else ->
            stringResource(
                if (out) R.string.till_cash_record_out_amount else R.string.till_cash_record_in_amount,
                amount.format(state.currency),
            )
    }
}

internal fun directionLabel(direction: Direction): Int =
    when (direction) {
        Direction.Out -> R.string.till_cash_direction_out
        Direction.In -> R.string.till_cash_direction_in
    }

/** The toast after the Engine recorded a movement. */
@Composable
internal fun recordedText(
    recorded: CashRecorded,
    currency: Currency,
): String =
    stringResource(
        if (recorded.direction == Direction.Out) R.string.till_cash_recorded_out else R.string.till_cash_recorded_in,
        recorded.amount.format(currency),
    )
