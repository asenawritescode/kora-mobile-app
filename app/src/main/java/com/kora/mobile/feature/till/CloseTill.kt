// The file is named for the page it draws; the actions are its only type.
@file:Suppress("MatchingDeclarationName", "TooManyFunctions")

package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaChip
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.components.ZanaMoneyField
import com.kora.mobile.design.components.ZanaSegmented
import com.kora.mobile.design.components.ZanaTextField
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money

/** What the cashier can do while closing the till. */
data class CloseTillActions(
    val onCount: (String) -> Unit,
    val onNext: () -> Unit,
    val onCancel: () -> Unit,
    val onRecount: () -> Unit,
    val onReason: (String) -> Unit,
    val onNote: (String) -> Unit,
    val onLeft: (String) -> Unit,
    val onHeld: (sale: String, void: Boolean) -> Unit,
    val onClose: () -> Unit,
    val onReportDone: () -> Unit,
    val onSeeReport: () -> Unit,
    val onOpenTill: () -> Unit,
    val onLeave: () -> Unit,
)

/** The close steps below the till header: count, difference, Z report, then the closed page. Stateless. */
@Composable
fun CloseTill(
    state: CloseTillUiState,
    actions: CloseTillActions,
    modifier: Modifier = Modifier,
) {
    if (state.step == CloseStep.Closed) {
        TillClosed(state, actions, modifier)
        return
    }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(ZanaTheme.colors.surface)
                .verticalScroll(rememberScrollState())
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Stepper(state.step)
        when (state.step) {
            CloseStep.Count -> CountStep(state, actions)
            CloseStep.Difference -> DifferenceStep(state, actions)
            else -> ReportStep(state, actions)
        }
    }
}

@Composable
private fun Stepper(step: CloseStep) {
    val labels =
        listOf(R.string.till_close_step_count, R.string.till_close_step_difference, R.string.till_close_step_report)
    val colors = ZanaTheme.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
        labels.forEachIndexed { index, label ->
            val reached = index <= step.ordinal
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(ZanaSpace.xs)
                        .background(if (reached) colors.ink else colors.line2, CircleShape),
                )
                Text(
                    stringResource(label),
                    style = if (index == step.ordinal) ZanaTheme.type.caption else ZanaTheme.type.small,
                    color = if (reached) colors.ink else colors.ink3,
                )
            }
        }
    }
}

@Composable
private fun StepTitle(
    title: String,
    text: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
        Text(title, style = ZanaTheme.type.title, color = ZanaTheme.colors.ink)
        if (text.isNotEmpty()) Text(text, style = ZanaTheme.type.body, color = ZanaTheme.colors.ink2)
    }
}

@Composable
private fun CountStep(
    state: CloseTillUiState,
    actions: CloseTillActions,
) {
    StepTitle(stringResource(R.string.till_close_count_title), stringResource(R.string.till_close_count_intro))
    ReportCard {
        ZanaMoneyField(
            value = state.counted,
            onValueChange = actions.onCount,
            label = stringResource(R.string.till_close_count_field),
            currency = state.currency,
            marker = ZanaFieldMarker.Required,
            error = if (state.countError) stringResource(R.string.till_close_count_error) else null,
            enabled = !state.loading,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    ZanaButton(
        label = stringResource(R.string.till_close_count_next),
        onClick = actions.onNext,
        fullWidth = true,
        busy = state.loading,
        busyLabel = stringResource(R.string.till_close_count_checking),
    )
    ZanaButton(
        label = stringResource(R.string.till_close_cancel),
        onClick = actions.onCancel,
        variant = ZanaButtonVariant.Quiet,
        fullWidth = true,
    )
}

@Composable
private fun DifferenceStep(
    state: CloseTillUiState,
    actions: CloseTillActions,
) {
    StepTitle(stringResource(R.string.till_close_difference_title), differenceSubtitle(state))
    state.cash?.let { CashDifferenceCard(it, state.currency) }
    if (state.needsReason) ReasonCard(state, actions)
    if (state.takesLeft) LeaveCard(state, actions.onLeft)
    if (state.held.isNotEmpty()) HeldCard(state, actions.onHeld)
    state.problem?.let { CloseProblemAlert(it) }
    Text(stringResource(R.string.till_close_ends), style = ZanaTheme.type.small, color = ZanaTheme.colors.ink2)
    Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s), verticalAlignment = Alignment.CenterVertically) {
        ZanaButton(
            label = stringResource(R.string.till_close_recount),
            onClick = actions.onRecount,
            variant = ZanaButtonVariant.Secondary,
            enabled = !state.busy,
            modifier = Modifier.weight(1f),
        )
        ZanaButton(
            label = stringResource(R.string.till_close_button),
            onClick = actions.onClose,
            busy = state.busy,
            busyLabel = stringResource(R.string.till_close_busy),
            modifier = Modifier.weight(3f),
        )
    }
}

@Composable
private fun differenceSubtitle(state: CloseTillUiState): String {
    val since = state.since?.let { stringResource(R.string.till_close_subtitle_since, it) }
    val sales = state.salesCount?.let { stringResource(R.string.till_close_subtitle_sales, it) }
    val separator = stringResource(R.string.till_close_subtitle_separator)
    return listOfNotNull(since, sales, state.cashier).joinToString(separator)
}

@Composable
private fun Tag(
    text: String,
    fill: Color,
    ink: Color,
) {
    Box(
        Modifier
            .background(fill, CircleShape)
            .padding(horizontal = ZanaSpace.compact, vertical = ZanaSpace.xs),
    ) {
        Text(text, style = ZanaTheme.type.caption, color = ink)
    }
}

@Composable
private fun CashDifferenceCard(
    cash: CashCheck,
    currency: Currency,
) {
    val colors = ZanaTheme.colors
    val difference = cash.difference
    val off = (difference?.minor ?: 0L) != 0L
    var open by rememberSaveable { mutableStateOf(false) }
    ReportCard(warn = off) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.till_close_cash),
                style = ZanaTheme.type.subheading,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            if (difference != null) {
                val (label, fill, ink) =
                    when {
                        difference.minor < 0 ->
                            Triple(R.string.till_close_tag_short, colors.amberTint, colors.amberInk)
                        difference.minor > 0 -> Triple(R.string.till_close_tag_over, colors.amberTint, colors.amberInk)
                        else -> Triple(R.string.till_close_tag_matches, colors.successTint, colors.successInk)
                    }
                Tag(stringResource(label), fill, ink)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
            cash.expected?.let { Figure(R.string.till_close_expected, it.format(currency), Modifier.weight(1f)) }
            cash.counted?.let { Figure(R.string.till_close_counted, it.format(currency), Modifier.weight(1f)) }
            difference?.let {
                val ink = if (off) colors.amberInk else colors.successInk
                Figure(R.string.till_close_difference, signed(it, currency), Modifier.weight(1f), ink)
            }
        }
        if (cash.terms.isNotEmpty()) ExpectedTerms(cash, currency, open) { open = !open }
    }
}

@Composable
private fun Figure(
    label: Int,
    value: String,
    modifier: Modifier,
    ink: Color = ZanaTheme.colors.ink,
) {
    Column(modifier) {
        Text(stringResource(label), style = ZanaTheme.type.small, color = ZanaTheme.colors.ink3)
        Text(value, style = ZanaTheme.type.subheading.tabular(), color = ink)
    }
}

@Composable
private fun ExpectedTerms(
    cash: CashCheck,
    currency: Currency,
    open: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ZanaSize.touch)
            .clickable(role = Role.Button, onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.till_close_how_expected),
            style = ZanaTheme.type.smallBold,
            color = ZanaTheme.colors.ink,
            modifier = Modifier.weight(1f),
        )
        Glyph(Icons.Outlined.KeyboardArrowDown)
    }
    if (open) {
        cash.terms.forEach { AmountRow(termLabel(it), it.amount.format(currency)) }
        cash.expected?.let {
            val label = stringResource(R.string.till_close_term_expected)
            AmountRow(label, it.format(currency), color = ZanaTheme.colors.ink)
        }
    }
}

@Composable
private fun termLabel(term: ExpectedTerm): String {
    val count = term.count ?: 0
    return when (term.kind) {
        ExpectedKind.Float -> stringResource(R.string.till_close_term_float)
        ExpectedKind.Sales -> stringResource(R.string.till_close_term_sales, count)
        ExpectedKind.Refunds -> stringResource(R.string.till_close_term_refunds, count)
        ExpectedKind.PayOuts -> stringResource(R.string.till_close_term_payouts, count)
        ExpectedKind.PayIns -> stringResource(R.string.till_close_term_payins, count)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReasonCard(
    state: CloseTillUiState,
    actions: CloseTillActions,
) {
    val short = (state.cash?.difference?.minor ?: 0L) < 0
    ReportCard {
        Text(
            stringResource(if (short) R.string.till_close_reason_short else R.string.till_close_reason_over),
            style = ZanaTheme.type.heading,
            color = ZanaTheme.colors.ink,
        )
        Text(
            stringResource(R.string.till_close_reason_text),
            style = ZanaTheme.type.small,
            color = ZanaTheme.colors.ink2,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
            state.reasons.forEach { reason ->
                ZanaChip(
                    label = reason,
                    selected = reason == state.reason,
                    onClick = { actions.onReason(reason) },
                    modifier = Modifier.semantics { role = Role.RadioButton },
                )
            }
        }
        if (state.reasonError) {
            Text(
                stringResource(R.string.till_close_reason_error),
                style = ZanaTheme.type.small,
                color = ZanaTheme.colors.redInk,
            )
        }
        if (state.takesNote) {
            ZanaTextField(
                value = state.note,
                onValueChange = actions.onNote,
                label = stringResource(R.string.till_close_note),
                marker = ZanaFieldMarker.Optional,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun LeaveCard(
    state: CloseTillUiState,
    onLeft: (String) -> Unit,
) {
    val counted = state.cash?.counted
    val left = state.currency.minorUnits(state.left)
    ReportCard {
        ZanaMoneyField(
            value = state.left,
            onValueChange = onLeft,
            label = stringResource(R.string.till_close_left),
            currency = state.currency,
            marker = ZanaFieldMarker.Optional,
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth(),
        )
        if (counted != null && left != null && left.minor <= counted.minor) {
            AmountRow(
                stringResource(R.string.till_close_safe),
                Money(counted.minor - left.minor).format(state.currency),
                color = ZanaTheme.colors.ink,
            )
        }
    }
}

@Composable
private fun HeldCard(
    state: CloseTillUiState,
    onHeld: (String, Boolean) -> Unit,
) {
    ReportCard {
        Text(
            stringResource(R.string.till_close_held_title, state.held.size),
            style = ZanaTheme.type.heading,
            color = ZanaTheme.colors.ink,
        )
        Text(stringResource(R.string.till_close_held_text), style = ZanaTheme.type.small, color = ZanaTheme.colors.ink2)
        val keep = stringResource(R.string.till_close_held_keep)
        val void = stringResource(R.string.till_close_held_void)
        val heldOptions = listOf(keep, void)
        state.held.forEach { choice ->
            Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
                val total = choice.total?.format(state.currency)
                AmountRow(choice.name, total.orEmpty())
                ZanaSegmented(
                    options = heldOptions,
                    selectedIndex = if (choice.void) 1 else 0,
                    onSelect = { onHeld(choice.sale, it == 1) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun CloseProblemAlert(problem: CloseProblem) {
    val refusal = (problem as? CloseProblem.Refused)?.message?.takeIf { it.isNotBlank() }
    val (title, text, tone) =
        when (problem) {
            is CloseProblem.Refused ->
                Triple(
                    R.string.till_close_refused_title,
                    refusal ?: stringResource(R.string.till_close_refused_fallback),
                    ZanaAlertTone.Danger,
                )
            CloseProblem.NeedsConnection ->
                Triple(
                    R.string.till_close_offline_title,
                    stringResource(R.string.till_close_offline_text),
                    ZanaAlertTone.Warning,
                )
            CloseProblem.NotConfirmed ->
                Triple(
                    R.string.till_close_unconfirmed_title,
                    stringResource(R.string.till_close_unconfirmed_text),
                    ZanaAlertTone.Warning,
                )
        }
    ZanaAlert(title = stringResource(title), message = text, tone = tone, announce = true)
}

@Composable
private fun ReportStep(
    state: CloseTillUiState,
    actions: CloseTillActions,
) {
    val report = state.report ?: return
    ReportClosedNotice(report, state.closed?.time.orEmpty())
    ShiftReport(report)
    ZanaButton(label = stringResource(R.string.till_report_done), onClick = actions.onReportDone, fullWidth = true)
}

/** "The till is closed": who ended the shift and when, the cash left for the next one, and where to go next. */
@Composable
fun TillClosed(
    state: CloseTillUiState,
    actions: CloseTillActions,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    val closed = state.closed
    Column(
        modifier = modifier.fillMaxSize().background(colors.surface).padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(ZanaSize.touch + ZanaSpace.s).background(colors.surface2, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Glyph(Icons.Outlined.Lock, tint = colors.ink2)
        }
        val counter = closed?.counter
        val title =
            if (counter != null) {
                stringResource(R.string.till_closed_title_counter, counter)
            } else {
                stringResource(R.string.till_closed_title)
            }
        Text(title, style = ZanaTheme.type.title, color = colors.ink, textAlign = TextAlign.Center)
        val ended =
            closed?.let { info ->
                info.cashier?.let { stringResource(R.string.till_closed_text, it, info.time) }
                    ?: stringResource(R.string.till_closed_text_plain, info.time)
            }
        val left = closed?.left?.let { stringResource(R.string.till_closed_left, it.format(state.currency)) }
        val text = listOfNotNull(ended, left).joinToString(" ")
        if (text.isNotEmpty()) {
            Text(text, style = ZanaTheme.type.body, color = colors.ink2, textAlign = TextAlign.Center)
        }
        ZanaButton(label = stringResource(R.string.till_closed_open), onClick = actions.onOpenTill, fullWidth = true)
        Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
            if (state.report != null) {
                ZanaButton(
                    label = stringResource(R.string.till_closed_see_report),
                    onClick = actions.onSeeReport,
                    variant = ZanaButtonVariant.Quiet,
                )
            }
            ZanaButton(
                label = stringResource(R.string.till_closed_leave),
                onClick = actions.onLeave,
                variant = ZanaButtonVariant.Quiet,
            )
        }
    }
}

/** The X report page body: reading, the report, or why there is none. */
@Composable
fun XReportPage(
    state: XReportState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(ZanaTheme.colors.surface)
                .verticalScroll(rememberScrollState())
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        when (state) {
            XReportState.Loading ->
                Text(
                    stringResource(R.string.till_report_loading),
                    style = ZanaTheme.type.body,
                    color = ZanaTheme.colors.ink2,
                )
            is XReportState.Loaded -> ShiftReport(state.report)
            XReportState.Unavailable ->
                ZanaAlert(
                    title = stringResource(R.string.till_report_unavailable_title),
                    message = stringResource(R.string.till_report_unavailable_text),
                    tone = ZanaAlertTone.Info,
                )
        }
    }
}
