package com.kora.mobile.feature.till

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kora.mobile.R
import com.kora.mobile.data.NumberSupply
import com.kora.mobile.data.SaleNumber
import com.kora.mobile.design.components.SCRIM_ALPHA
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.theme.LocalZanaType
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.ZanaTillSize
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.design.theme.withTakePaymentText
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.till.CartLine

/**
 * One line of the open sale as the sheet shows it: the cart line, the item's name and how many are in stock
 * ([stock] null when the item is not counted).
 */
data class SaleLineView(
    val line: CartLine,
    val name: String,
    val stock: Int? = null,
) {
    /** How many are in stock when the sale asks for more than that; null when the line is within stock. */
    val shortStock: Int? get() = stock?.takeIf { line.quantity > it }
}

/** Everything the sale sheet shows. [number] is null until the sale has taken a number. */
data class SaleSheetState(
    val lines: List<SaleLineView>,
    val currency: Currency,
    val number: SaleNumber? = null,
    val supply: NumberSupply? = null,
    /** False when the Engine publishes no hold operation for this user: the button is then not drawn. */
    val holdOffered: Boolean = true,
    /** How many sales are held on this till; null when the Engine publishes no held list for this user. */
    val heldCount: Int? = null,
) {
    val total: Money get() = lines.fold(Money(0)) { sum, view -> sum + view.line.amount }
    val itemCount: Int get() = lines.sumOf { it.line.quantity }

    /** Hold keeps a sale that has something in it. */
    val canHold: Boolean get() = lines.isNotEmpty()

    /** The first line asking for more than the stock, or null when none does: the reason payment may be blocked. */
    val shortLine: SaleLineView? get() = lines.firstOrNull { it.shortStock != null }

    /** Payment needs a line, every line within stock, and a sale number. */
    val canTakePayment: Boolean
        get() = lines.isNotEmpty() && lines.none { it.shortStock != null } && number is SaleNumber.Assigned
}

/** What the cashier can do in the sheet. A minus on a quantity of 1 calls [onRemove]. */
data class SaleSheetActions(
    val onClose: () -> Unit,
    val onHold: () -> Unit,
    val onSetQuantity: (itemKey: String, quantity: Int) -> Unit,
    val onRemove: (itemKey: String) -> Unit,
    val onTakePayment: () -> Unit,
    val onOpenHeld: () -> Unit = {},
)

/**
 * The sale as a bottom sheet over the till, 48 dp below the top, with 16 dp top corners. Built on
 * [ModalBottomSheet] and the scrim of the design sheet; the design `ZanaSheet` has 28 dp corners and a titled
 * header with a close cross, which this board does not draw.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleSheet(
    state: SaleSheetState,
    actions: SaleSheetActions,
    modifier: Modifier = Modifier,
    panel: @Composable (Modifier) -> Unit = { SaleSheetPanel(state, actions, it) },
) {
    ModalBottomSheet(
        onDismissRequest = actions.onClose,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RectangleShape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = SCRIM_ALPHA),
        dragHandle = null,
    ) {
        panel(Modifier.padding(top = ZanaTillSize.sheetInset))
    }
}

/** The sheet's paper panel: header with close and Hold, the lines, and the total with Take payment. */
@Composable
internal fun SaleSheetPanel(
    state: SaleSheetState,
    actions: SaleSheetActions,
    modifier: Modifier = Modifier,
    notice: @Composable () -> Unit = {},
) {
    val colors = ZanaTheme.colors
    val title = (state.number as? SaleNumber.Assigned)?.sale ?: stringResource(R.string.till_sale_new)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .clip(RoundedCornerShape(topStart = ZanaRadius.xl, topEnd = ZanaRadius.xl))
                .background(colors.paper)
                .semantics { paneTitle = title },
    ) {
        SheetHeader(title = title, state = state, actions = actions)
        HorizontalDivider(thickness = ZanaBorder.hairline, color = colors.line)
        NumbersAlert(state)
        notice()
        if (state.lines.isEmpty()) {
            EmptySale(Modifier.weight(1f))
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(state.lines, key = { it.line.itemKey }) { view -> SaleLine(view, state.currency, actions) }
            }
        }
        SheetFooter(state, actions)
    }
}

@Composable
private fun SheetHeader(
    title: String,
    state: SaleSheetState,
    actions: SaleSheetActions,
) {
    val canHold = state.canHold
    val holdOffered = state.holdOffered
    val colors = ZanaTheme.colors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = ZanaSpace.s, end = ZanaSpace.l)
                .padding(vertical = ZanaSpace.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        TillTouch(
            onClick = actions.onClose,
            description = stringResource(R.string.till_sale_close),
            radius = ZanaRadius.md,
        ) {
            Glyph(Icons.Filled.KeyboardArrowDown)
        }
        Text(
            text = title,
            style = ZanaTheme.type.subheading.copy(fontWeight = FontWeight.Bold),
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (holdOffered) {
            TillTouch(
                onClick = actions.onHold,
                enabled = canHold,
                radius = ZanaRadius.md,
                modifier = Modifier.alpha(if (canHold) 1f else HOLD_OFF),
            ) {
                val shape = RoundedCornerShape(ZanaRadius.md)
                Box(
                    modifier =
                        Modifier
                            .height(ZanaTillSize.outlinedControl)
                            .background(colors.paper, shape)
                            .border(BorderStroke(ZanaBorder.hairline, colors.line2), shape)
                            .padding(horizontal = ZanaSpace.m),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.till_sale_hold),
                        style = ZanaTheme.type.button,
                        color = colors.ink,
                        maxLines = 1,
                    )
                }
            }
        }
        state.heldCount?.let { HeldButton(it, actions.onOpenHeld) }
    }
}

private const val HOLD_OFF = 0.5f

private fun TextStyle.boldFigures(): TextStyle = copy(fontWeight = FontWeight.Bold).tabular()

@Composable
private fun NumbersAlert(state: SaleSheetState) {
    val supply = state.supply
    val tone: ZanaAlertTone
    val title: String
    val text: String
    when {
        state.number is SaleNumber.OutOfNumbers -> {
            tone = ZanaAlertTone.Danger
            title = stringResource(R.string.till_numbers_out_title)
            text = stringResource(R.string.till_numbers_out_text)
        }
        supply is NumberSupply.Low -> {
            tone = ZanaAlertTone.Warning
            title = stringResource(R.string.till_numbers_low_title, supply.remaining)
            text = stringResource(R.string.till_numbers_low_text)
        }
        supply is NumberSupply.Exhausted -> {
            tone = ZanaAlertTone.Warning
            title = stringResource(R.string.till_numbers_last_title)
            text = stringResource(R.string.till_numbers_last_text)
        }
        else -> return
    }
    ZanaAlert(
        title = title,
        message = text,
        tone = tone,
        announce = tone == ZanaAlertTone.Danger,
        modifier = Modifier.padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.m),
    )
}

@Composable
private fun EmptySale(modifier: Modifier = Modifier) {
    val colors = ZanaTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = ZanaSpace.xl, vertical = ZanaSpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        Glyph(Icons.Outlined.ShoppingCart, size = ZanaSpace.xxl, tint = colors.ink3)
        Text(
            text = stringResource(R.string.till_sale_empty),
            style = ZanaTheme.type.body,
            color = colors.ink2,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SaleLine(
    view: SaleLineView,
    currency: Currency,
    actions: SaleSheetActions,
) {
    val colors = ZanaTheme.colors
    val line = view.line
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = ZanaSpace.l, end = ZanaSpace.s)
                    .padding(top = ZanaSpace.m, bottom = ZanaSpace.s),
        ) {
            Row(
                modifier = Modifier.padding(end = ZanaSpace.s),
                horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
            ) {
                Text(
                    text = view.name,
                    style = ZanaTheme.type.bodyStrong,
                    color = colors.ink,
                    modifier = Modifier.weight(1f).alignByBaseline(),
                )
                Text(
                    text = line.amount.format(currency),
                    style = ZanaTheme.type.bodyStrong.boldFigures(),
                    color = colors.ink,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.till_sale_each, line.unitPrice.format(currency)),
                    style = ZanaTheme.type.small.tabular(),
                    color = colors.ink3,
                    modifier = Modifier.padding(end = ZanaSpace.s),
                )
                Spacer(Modifier.weight(1f))
                Stepper(view, actions)
                TillTouch(
                    onClick = { actions.onRemove(line.itemKey) },
                    description = stringResource(R.string.till_sale_remove, view.name),
                    radius = ZanaRadius.md,
                ) {
                    Glyph(Icons.Outlined.DeleteOutline, size = ZanaSize.iconSmall, tint = colors.ink3)
                }
            }
            view.shortStock?.let { left ->
                Text(
                    text = stringResource(R.string.till_sale_stock_error, left),
                    style = ZanaTheme.type.smallStrong,
                    color = colors.red,
                    modifier =
                        Modifier
                            .padding(end = ZanaSpace.s)
                            .semantics { liveRegion = LiveRegionMode.Assertive },
                )
            }
        }
        HorizontalDivider(thickness = ZanaBorder.hairline, color = colors.lineFaint)
    }
}

/** Minus, count, plus in one group. Buttons are 48 dp tall; the border is drawn 36 dp tall, as on the board. */
@Composable
private fun Stepper(
    view: SaleLineView,
    actions: SaleSheetActions,
) {
    val colors = ZanaTheme.colors
    val line = view.line
    val border = colors.line2
    val description = stringResource(R.string.till_sale_quantity, view.name)
    Row(
        modifier =
            Modifier
                .height(ZanaSize.touch)
                .drawBehind {
                    val stroke = ZanaBorder.hairline.toPx()
                    val drawn = ZanaTillSize.outlinedControl.toPx()
                    val radius = CornerRadius(ZanaRadius.snug.toPx())
                    drawRoundRect(
                        color = border,
                        topLeft = Offset(stroke / 2, (size.height - drawn) / 2 + stroke / 2),
                        size = Size(size.width - stroke, drawn - stroke),
                        cornerRadius = radius,
                        style = Stroke(stroke),
                    )
                }.semantics(mergeDescendants = false) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(
            icon = Icons.Filled.Remove,
            description = stringResource(R.string.till_sale_one_less),
            onClick = {
                if (line.quantity > 1) {
                    actions.onSetQuantity(line.itemKey, line.quantity - 1)
                } else {
                    actions.onRemove(line.itemKey)
                }
            },
        )
        Text(
            text = line.quantity.toString(),
            style = ZanaTheme.type.bodyStrong.boldFigures(),
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier =
                Modifier
                    .widthIn(min = ZanaSize.touch - ZanaSpace.m)
                    .semantics { liveRegion = LiveRegionMode.Polite },
        )
        StepButton(
            icon = Icons.Filled.Add,
            description = stringResource(R.string.till_sale_one_more),
            onClick = { actions.onSetQuantity(line.itemKey, line.quantity + 1) },
        )
    }
}

@Composable
private fun StepButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    TillTouch(onClick = onClick, description = description, radius = ZanaRadius.snug) {
        Glyph(icon, size = ZanaSize.iconSmall)
    }
}

@Composable
private fun SheetFooter(
    state: SaleSheetState,
    actions: SaleSheetActions,
) {
    val colors = ZanaTheme.colors
    val format = ZanaTheme.type.compact.tabular()
    Column {
        HorizontalDivider(thickness = ZanaBorder.hairline, color = colors.line)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.comfy),
            verticalArrangement = Arrangement.spacedBy(ZanaTillSize.footerGap),
        ) {
            val amount = state.total.format(state.currency)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val count = pluralStringResource(R.plurals.till_sale_items, state.itemCount, state.itemCount)
                Text(count, style = format, color = colors.ink2)
                Text(amount, style = format, color = colors.ink2)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val big = ZanaTheme.type.title.tabular()
                Text(stringResource(R.string.till_sale_total), style = big, color = colors.ink)
                Text(amount, style = big, color = colors.ink)
            }
            state.shortLine?.shortStock?.let { left ->
                // Why Take payment is off, right above the button, where the footer is always in view.
                Text(
                    text = stringResource(R.string.till_sale_stock_error, left),
                    style = ZanaTheme.type.smallStrong,
                    color = colors.red,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                )
            }
            CompositionLocalProvider(LocalZanaType provides ZanaTheme.type.withTakePaymentText()) {
                ZanaButton(
                    label = stringResource(R.string.till_sale_take_payment),
                    onClick = actions.onTakePayment,
                    modifier = Modifier.padding(top = ZanaTillSize.footerGap).height(ZanaTillSize.takePayment),
                    fullWidth = true,
                    enabled = state.canTakePayment,
                )
            }
        }
    }
}
