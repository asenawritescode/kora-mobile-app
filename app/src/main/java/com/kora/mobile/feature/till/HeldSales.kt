package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.ZanaTillSize
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money

/** "Held (n)": a ghost button that opens the held list. */
@Composable
internal fun HeldButton(
    count: Int,
    onClick: () -> Unit,
) {
    TillTouch(
        onClick = onClick,
        description = pluralStringResource(R.plurals.held_button_description, count, count),
        radius = ZanaRadius.md,
    ) {
        Box(
            modifier = Modifier.height(ZanaTillSize.outlinedControl).padding(horizontal = ZanaSpace.s),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.held_button, count),
                style = ZanaTheme.type.button,
                color = ZanaTheme.colors.ink,
                maxLines = 1,
            )
        }
    }
}

/**
 * The held list as a till screen (WS-Till `held-list`): back and title, a note when the open sale will be swapped
 * out, then one card per held sale with Recall and Delete. [openTotal] is the open sale's total, or null when the
 * open sale is empty.
 */
@Composable
fun HeldSales(
    state: HeldSalesState,
    openTotal: Money?,
    actions: HeldSalesActions,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    Box(modifier.fillMaxSize().background(colors.surface), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = ZanaTillSize.heldColumn).fillMaxWidth(),
            contentPadding =
                PaddingValues(
                    start = ZanaSpace.l,
                    end = ZanaSpace.l,
                    top = ZanaSpace.xl,
                    bottom = ZanaTillSize.heldEmptyVertical,
                ),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.compact),
        ) {
            item { TitleRow(state, actions.onClose) }
            state.problem?.let { problem -> item { ProblemNote(problem) } }
            if (openTotal != null && state.sales.isNotEmpty()) item { SwapNote(openTotal, state.currency) }
            when {
                state.sales.isNotEmpty() ->
                    items(state.sales, key = { it.sale }) { sale -> HeldCard(sale, state, actions) }
                state.loading -> item { Quiet(stringResource(R.string.held_loading)) }
                else -> item { EmptyNote() }
            }
        }
    }
}

@Composable
private fun TitleRow(
    state: HeldSalesState,
    onBack: () -> Unit,
) {
    val colors = ZanaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = ZanaSpace.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        TillTouch(
            onClick = onBack,
            description = stringResource(R.string.held_back),
            radius = ZanaRadius.md,
        ) {
            Glyph(Icons.AutoMirrored.Filled.KeyboardArrowLeft)
        }
        Column {
            Text(
                text = stringResource(R.string.held_title),
                style = ZanaTheme.type.pageTitle,
                color = colors.ink,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.held_subline, state.count, state.limit),
                style = ZanaTheme.type.small,
                color = colors.ink3,
            )
        }
    }
}

@Composable
private fun SwapNote(
    total: Money,
    currency: Currency,
) {
    val colors = ZanaTheme.colors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.infoTint, RoundedCornerShape(ZanaRadius.lg))
                .padding(horizontal = ZanaSpace.comfy, vertical = ZanaSpace.m)
                .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.compact),
    ) {
        Glyph(Icons.Outlined.Info, tint = colors.infoInk)
        Text(
            text = stringResource(R.string.held_swap_banner, total.format(currency)),
            style = ZanaTheme.type.compact,
            color = colors.infoInk,
        )
    }
}

@Composable
private fun ProblemNote(problem: HeldProblem) {
    val message =
        when (problem) {
            HeldProblem.CannotLoad -> stringResource(R.string.held_problem_cannot_load)
            HeldProblem.CannotSave -> stringResource(R.string.held_problem_cannot_save)
            HeldProblem.NeedsConnection -> stringResource(R.string.held_problem_needs_connection)
            is HeldProblem.Refused ->
                problem.message.ifBlank { stringResource(R.string.held_problem_refused) }
            is HeldProblem.ItemsGone ->
                stringResource(R.string.held_problem_items_gone, problem.names.joinToString(", "))
        }
    ZanaAlert(
        title = stringResource(R.string.held_problem_title),
        message = message,
        tone = ZanaAlertTone.Danger,
        announce = true,
    )
}

@Composable
private fun Quiet(text: String) {
    Text(
        text = text,
        style = ZanaTheme.type.body,
        color = ZanaTheme.colors.ink2,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = ZanaSpace.xl),
    )
}

@Composable
private fun EmptyNote() {
    val colors = ZanaTheme.colors
    val dash = colors.line2
    val radius = ZanaRadius.card
    Text(
        text = stringResource(R.string.held_empty),
        style = ZanaTheme.type.compact,
        color = colors.ink2,
        textAlign = TextAlign.Center,
        modifier =
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val stroke = Stroke(width = ZanaBorder.hairline.toPx(), pathEffect = DASHES)
                    drawRoundRect(dash, cornerRadius = CornerRadius(radius.toPx()), style = stroke)
                }.padding(vertical = ZanaTillSize.heldEmptyVertical, horizontal = ZanaTillSize.heldEmptyHorizontal),
    )
}

private val DASHES = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))

@Composable
private fun HeldCard(
    sale: HeldSale,
    state: HeldSalesState,
    actions: HeldSalesActions,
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
        Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
            Text(
                text = sale.title,
                style = ZanaTheme.type.subheading,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = sale.total.format(state.currency),
                style = ZanaTheme.type.subheading.tabular(),
                color = colors.ink,
            )
        }
        Text(text = meta(sale), style = ZanaTheme.type.small, color = colors.ink3)
        sale.summary?.let { Text(text = it, style = ZanaTheme.type.compact, color = colors.ink2) }
        Row(horizontalArrangement = Arrangement.spacedBy(ZanaTillSize.footerGap)) {
            val recall = stringResource(R.string.held_recall_description, sale.title)
            val delete = stringResource(R.string.held_delete_description, sale.title)
            ZanaButton(
                label = stringResource(R.string.held_recall),
                onClick = { actions.onRecall(sale.sale) },
                enabled = !state.busy,
                modifier = Modifier.weight(2f).semantics { contentDescription = recall },
            )
            if (state.deleteOffered) {
                ZanaButton(
                    label = stringResource(R.string.held_delete),
                    onClick = { actions.onDelete(sale.sale) },
                    variant = ZanaButtonVariant.DangerQuiet,
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f).semantics { contentDescription = delete },
                )
            }
        }
    }
}

@Composable
private fun meta(sale: HeldSale): String =
    when {
        sale.heldAt == null -> sale.sale
        sale.heldBy == null -> stringResource(R.string.held_meta, sale.sale, sale.heldAt)
        else -> stringResource(R.string.held_meta_with_cashier, sale.sale, sale.heldAt, sale.heldBy)
    }

/** Shows the toast of [state] once, then tells the view model it was shown. */
@Composable
internal fun HeldToast(
    state: HeldSalesState,
    snackbar: ZanaSnackbarState,
    onShown: () -> Unit,
) {
    val message = state.message
    val text =
        when (message) {
            is HeldMessage.Recalled ->
                stringResource(R.string.held_toast_recalled, message.title) +
                    message.swapped?.let { stringResource(R.string.held_toast_swapped, it) }.orEmpty() +
                    message.short
                        .takeIf { it.isNotEmpty() }
                        ?.let { stringResource(R.string.held_toast_stock, it.joinToString(", ")) }
                        .orEmpty()
            is HeldMessage.Deleted -> stringResource(R.string.held_toast_deleted, message.sale)
            null -> null
        }
    LaunchedEffect(message) {
        if (text != null) {
            onShown()
            snackbar.show(text)
        }
    }
}
