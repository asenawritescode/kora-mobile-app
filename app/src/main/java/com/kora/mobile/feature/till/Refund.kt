@file:Suppress("TooManyFunctions")

package com.kora.mobile.feature.till

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import com.kora.mobile.R
import com.kora.mobile.design.components.FieldDecoration
import com.kora.mobile.design.components.FieldMode
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaCheckbox
import com.kora.mobile.design.components.ZanaChip
import com.kora.mobile.design.components.ZanaFieldInput
import com.kora.mobile.design.components.ZanaSnackbarHost
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.design.theme.LocalZanaType
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaRefundSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.ZanaTillSize
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.design.theme.withTakePaymentText
import com.kora.mobile.design.theme.zanaInputFocus
import com.kora.mobile.domain.Currency
import kotlinx.coroutines.launch

/**
 * The refund page: the till header, the receipt number, and for the sale found its lines, the reason and the one
 * button. Stateless; [snackbar] shows "Refunded" once. The money always goes back in cash, so there is no method
 * choice to draw.
 */
@Composable
fun RefundScreen(
    state: RefundUiState,
    actions: RefundActions,
    snackbar: ZanaSnackbarState,
    modifier: Modifier = Modifier,
    focusSearch: Boolean = true,
) {
    val colors = ZanaTheme.colors
    Column(modifier.fillMaxSize().background(colors.surface)) {
        TillHeader(connection = state.connection, onBack = actions.onBack)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(start = ZanaSpace.l, end = ZanaSpace.l, top = ZanaSpace.xl)
                        .padding(bottom = ZanaRefundSize.pageBottom),
                verticalArrangement = Arrangement.spacedBy(ZanaSpace.l),
            ) {
                TitleRow(actions.onBack)
                ReceiptField(state.receipt, actions, focusSearch)
                Lookup(state, actions)
            }
            ZanaSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
    val refunded = state.refunded?.let { stringResource(R.string.refund_done, it.format(state.currency)) }
    val coroutines = rememberCoroutineScope()
    LaunchedEffect(refunded) {
        if (refunded != null) {
            actions.onMessageShown()
            coroutines.launch { snackbar.show(refunded) }
        }
    }
}

@Composable
private fun TitleRow(onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        TillTouch(
            onClick = onBack,
            description = stringResource(R.string.refund_back),
            radius = ZanaRadius.md,
        ) {
            Glyph(Icons.AutoMirrored.Filled.KeyboardArrowLeft)
        }
        Text(
            text = stringResource(R.string.refund_title),
            style = ZanaTheme.type.pageTitle,
            color = ZanaTheme.colors.ink,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun ReceiptField(
    value: String,
    actions: RefundActions,
    focusSearch: Boolean,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val requester = remember { FocusRequester() }
    val label = stringResource(R.string.refund_search_label)
    LaunchedEffect(focusSearch) { if (focusSearch) requester.requestFocus() }
    Box(Modifier.fillMaxWidth().zanaInputFocus(focused = focused, radius = ZanaRadius.lg)) {
        ZanaFieldInput(
            value = value,
            onValueChange = actions.onReceiptChange,
            decoration =
                FieldDecoration(
                    placeholder = stringResource(R.string.refund_search_hint),
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = ZanaTheme.colors.ink2)
                    },
                ),
            mode = FieldMode(singleLine = true, minLines = 1, maxLines = 1, enabled = true, readOnly = false),
            isError = false,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { actions.onFind() }),
            visualTransformation = VisualTransformation.None,
            textStyle = ZanaTheme.type.input,
            interactionSource = interaction,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = ZanaRefundSize.searchHeight)
                    .focusRequester(requester)
                    .semantics { contentDescription = label },
        )
    }
}

@Composable
private fun Lookup(
    state: RefundUiState,
    actions: RefundActions,
) {
    when (val lookup = state.lookup) {
        RefundLookup.Idle -> Unit
        RefundLookup.Searching -> Note(R.string.refund_searching)
        RefundLookup.NotFound -> Note(R.string.refund_not_found)
        RefundLookup.Unavailable -> Note(R.string.refund_unavailable)
        is RefundLookup.Found -> {
            SaleCard(lookup.sale, state, actions)
            CompositionLocalProvider(LocalZanaType provides ZanaTheme.type.withTakePaymentText()) {
                ZanaButton(
                    label = buttonLabel(state),
                    onClick = actions.onRefund,
                    busy = state.busy,
                    fullWidth = true,
                    modifier = Modifier.height(ZanaTillSize.takePayment),
                )
            }
        }
    }
}

@Composable
private fun buttonLabel(state: RefundUiState): String =
    if (state.anySelected) {
        stringResource(R.string.refund_button_cash, state.total.format(state.currency))
    } else {
        stringResource(R.string.refund_button)
    }

@Composable
private fun Note(text: Int) {
    val colors = ZanaTheme.colors
    Text(
        text = stringResource(text),
        style = ZanaTheme.type.compact,
        color = colors.ink2,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.paper, RoundedCornerShape(ZanaRadius.lg))
                .border(BorderStroke(ZanaBorder.hairline, colors.line), RoundedCornerShape(ZanaRadius.lg))
                .padding(ZanaSpace.xl)
                .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SaleCard(
    sale: RefundSale,
    state: RefundUiState,
    actions: RefundActions,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.card)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.paper, shape)
                .border(BorderStroke(ZanaBorder.hairline, colors.line), shape)
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
            Text(sale.number, style = ZanaTheme.type.subheading, color = colors.ink)
            Text(saleMeta(sale), style = ZanaTheme.type.small, color = colors.ink3)
        }
        if (sale.lines.isEmpty()) {
            Text(stringResource(R.string.refund_nothing_left), style = ZanaTheme.type.compact, color = colors.ink2)
            return@Column
        }
        Column {
            Text(
                text = stringResource(R.string.refund_items),
                style = ZanaTheme.type.smallStrong,
                color = colors.ink2,
                modifier = Modifier.padding(bottom = ZanaSpace.s),
            )
            sale.lines.forEach { line -> LineRow(line, state.currency, actions.onToggleLine) }
        }
        Text(stringResource(R.string.refund_why), style = ZanaTheme.type.smallStrong, color = colors.ink2)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
            state.reasons.forEach { reason ->
                ZanaChip(label = reason, selected = reason == state.reason, onClick = { actions.onReason(reason) })
            }
        }
        ZanaCheckbox(
            state = if (state.restock) ToggleableState.On else ToggleableState.Off,
            label = stringResource(R.string.refund_restock),
            onClick = actions.onToggleRestock,
        )
        state.problem?.let { ProblemText(it) }
    }
}

@Composable
private fun LineRow(
    line: RefundLine,
    currency: Currency,
    onToggle: (String) -> Unit,
) {
    val colors = ZanaTheme.colors
    HorizontalDivider(thickness = ZanaBorder.hairline, color = colors.lineFaint)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = ZanaRefundSize.lineHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        val quantity = line.quantity.stripTrailingZeros().toPlainString()
        ZanaCheckbox(
            state = if (line.selected) ToggleableState.On else ToggleableState.Off,
            label = stringResource(R.string.refund_line, quantity, line.item),
            onClick = { onToggle(line.id) },
            modifier = Modifier.weight(1f),
        )
        Text(line.amount.format(currency), style = ZanaTheme.type.bodyStrong.tabular(), color = colors.ink)
    }
}

@Composable
private fun saleMeta(sale: RefundSale): String {
    val whenText =
        when (val sold = sale.whenSold) {
            is SaleWhen.Today -> stringResource(R.string.refund_when_today, sold.time)
            is SaleWhen.On -> sold.text
            SaleWhen.Unknown -> null
        }
    return listOfNotNull(whenText, sale.method, sale.customer, sale.cashier).joinToString(" · ")
}

@Composable
private fun ProblemText(problem: RefundProblem) {
    when (problem) {
        RefundProblem.NoLines -> RedLine(stringResource(R.string.refund_none_ticked))
        RefundProblem.ReasonRequired -> RedLine(stringResource(R.string.refund_pick_reason))
        RefundProblem.Offline -> ProblemAlert(stringResource(R.string.refund_offline), ZanaAlertTone.Warning)
        RefundProblem.NotConfirmed -> ProblemAlert(stringResource(R.string.refund_not_confirmed), ZanaAlertTone.Warning)
        is RefundProblem.Refused ->
            ProblemAlert(
                problem.message?.takeIf(String::isNotBlank) ?: stringResource(R.string.refund_refused),
                ZanaAlertTone.Danger,
            )
    }
}

@Composable
private fun RedLine(text: String) {
    Text(
        text = text,
        style = ZanaTheme.type.smallStrong,
        color = ZanaTheme.colors.red,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
    )
}

@Composable
private fun ProblemAlert(
    message: String,
    tone: ZanaAlertTone,
) {
    ZanaAlert(
        title = stringResource(R.string.refund_problem_title),
        message = message,
        tone = tone,
        announce = true,
    )
}
