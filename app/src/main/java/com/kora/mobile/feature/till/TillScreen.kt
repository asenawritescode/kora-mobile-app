package com.kora.mobile.feature.till

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.kora.mobile.R
import com.kora.mobile.data.SaleNumber
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaSnackbarHost
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.feature.states.LoadErrorPage

/**
 * The till: header, the finder, the sale bar, and over them the sale sheet (lines, then cash, then done). Stateless;
 * [snackbar] shows the toasts of the till and of the gate around it.
 */
@Composable
fun TillScreen(
    state: TillUiState,
    actions: TillActions,
    snackbar: ZanaSnackbarState,
    modifier: Modifier = Modifier,
    held: HeldSalesUi? = null,
) {
    val colors = ZanaTheme.colors
    val listOpen = held?.state?.open == true
    Column(modifier.fillMaxSize().background(colors.paper)) {
        TillHeader(connection = state.connection, onBack = actions.onBack, onMenu = actions.onMenu)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                held != null && listOpen ->
                    HeldSales(held.state, state.sale.total.takeIf { state.sale.itemCount > 0 }, held.actions)
                state.loadFailed -> LoadErrorPage(stringResource(R.string.till_items_check_code), actions.onRetry)
                state.loading ->
                    Text(
                        text = stringResource(R.string.till_items_loading),
                        style = ZanaTheme.type.body,
                        color = colors.ink2,
                        modifier = Modifier.align(Alignment.Center),
                    )
                else -> Finder(state.finder, actions.finder, Modifier.fillMaxSize())
            }
            ZanaSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
        if (!listOpen) {
            Box(Modifier.background(colors.paper).navigationBarsPadding()) {
                SaleBar(state.sale.itemCount, state.sale.total, state.currency, actions.onReview)
            }
        }
    }
    TillToast(state, actions, snackbar)
    if (held != null) {
        HeldToast(held.state, snackbar, held.actions.onMessageShown)
        BackHandler(enabled = listOpen, onBack = held.actions.onClose)
    }
    if (state.step != SaleStep.Items) {
        val shown = state.copy(sale = state.sale.copy(heldCount = held?.state?.count))
        val sheet = sheetActions(actions, state.step)
        SaleSheet(shown.sale, sheet) { padding -> TillSheetPanel(shown, actions, padding) }
    }
}

/** Shows the till's one-time notice as a toast, then clears it. */
@Composable
private fun TillToast(
    state: TillUiState,
    actions: TillActions,
    snackbar: ZanaSnackbarState,
) {
    val held = stringResource(R.string.till_message_held)
    val text =
        when (val message = state.message) {
            TillMessage.Held -> held
            null -> null
        }
    LaunchedEffect(state.message) {
        if (text != null) {
            actions.onMessageShown()
            snackbar.show(text)
        }
    }
}

private fun sheetActions(
    actions: TillActions,
    step: SaleStep,
) = SaleSheetActions(
    onClose = if (step == SaleStep.Done) actions.onNewSale else actions.onCloseSheet,
    onHold = actions.onHold,
    onSetQuantity = actions.onSetQuantity,
    onRemove = actions.onRemove,
    onTakePayment = actions.onTakePayment,
    onOpenHeld = actions.onOpenHeld,
)

/** The sheet's paper panel for the step: the lines, the cash payment, or the paid sale. */
@Composable
internal fun TillSheetPanel(
    state: TillUiState,
    actions: TillActions,
    modifier: Modifier = Modifier,
) {
    when (state.step) {
        SaleStep.Pay ->
            PanelFrame(state.sale, onBack = actions.onCloseSheet, modifier = modifier) {
                PayCash(
                    total = state.sale.total,
                    currency = state.currency,
                    cashGiven = state.cashGiven,
                    onCashGivenChange = actions.onCashGiven,
                    onTakeCash = actions.onTakeCash,
                    problem = state.problem,
                )
            }
        SaleStep.Done ->
            PanelFrame(state.sale, onBack = null, title = state.paid?.number, modifier = modifier) {
                state.paid?.let {
                    SaleDone(it.number, it.total, it.change, state.currency, actions.onNewSale)
                }
            }
        else ->
            SaleSheetPanel(
                state.sale,
                sheetActions(actions, state.step),
                modifier,
                notice = {
                    state.problem?.let {
                        ProblemAlert(it, Modifier.padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.m))
                    }
                },
            )
    }
}

/** Why the sale was not saved, in the Engine's words when it gave any. Drawn on the sheet, never as a toast. */
@Composable
internal fun ProblemAlert(
    problem: SaleProblem,
    modifier: Modifier = Modifier,
) {
    val message =
        when (problem) {
            is SaleProblem.Refused -> problem.text
            SaleProblem.NotAccepted -> stringResource(R.string.till_problem_not_accepted)
            SaleProblem.CannotSave -> stringResource(R.string.till_problem_cannot_save)
            SaleProblem.NeedsConnection -> stringResource(R.string.till_problem_needs_connection)
        }
    ZanaAlert(
        title = stringResource(R.string.till_problem_title),
        message = message,
        tone = ZanaAlertTone.Danger,
        announce = true,
        modifier = modifier,
    )
}

/** The sheet's frame for the payment steps: the same paper, corners and header as the lines, with a way back. */
@Composable
private fun PanelFrame(
    sale: SaleSheetState,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable () -> Unit,
) {
    val colors = ZanaTheme.colors
    val heading = title ?: (sale.number as? SaleNumber.Assigned)?.sale ?: stringResource(R.string.till_sale_new)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .clip(RoundedCornerShape(topStart = ZanaRadius.xl, topEnd = ZanaRadius.xl))
                .background(colors.paper)
                .semantics { paneTitle = heading },
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = ZanaSpace.s, end = ZanaSpace.l)
                    .padding(vertical = ZanaSpace.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
        ) {
            if (onBack != null) {
                TillTouch(
                    onClick = onBack,
                    description = stringResource(R.string.till_pay_back),
                    radius = ZanaRadius.md,
                ) {
                    Glyph(Icons.AutoMirrored.Filled.KeyboardArrowLeft)
                }
            } else {
                Box(Modifier.padding(start = ZanaSpace.m))
            }
            Text(
                text = heading,
                style = ZanaTheme.type.subheading.copy(fontWeight = FontWeight.Bold),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HorizontalDivider(thickness = ZanaBorder.hairline, color = colors.line)
        content()
    }
}
