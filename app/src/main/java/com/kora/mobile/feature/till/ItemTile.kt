package com.kora.mobile.feature.till

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.kora.mobile.R
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaItemSize
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.note
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.domain.Currency

private const val DIMMED = 0.55f

/** Where the stock count of a row is drawn. */
enum class StockPlacement { Right, InDetail, None }

/** The looks of one list row: [active] is the row the keyboard action adds. */
data class RowLook(
    val active: Boolean = false,
    val stock: StockPlacement = StockPlacement.Right,
    val quantity: Int = 1,
    val highlight: List<String> = emptyList(),
)

/** A favourite tile: name, size line, price and, when it is in the sale, a count and an accent border. */
@Composable
fun ItemTile(
    item: FinderItem,
    currency: Currency,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    val type = ZanaTheme.type
    val out = item.stockLevel == StockLevel.Out
    val price = item.price.format(currency)
    val inSale = stringResource(R.string.finder_in_sale, item.inSale)
    val addLabel = stringResource(R.string.finder_add_description, item.title, price)
    Surface(
        onClick = onAdd,
        modifier =
            modifier
                .defaultMinSize(minHeight = ZanaItemSize.tileMin)
                .alpha(if (out) DIMMED else 1f)
                .semantics {
                    role = Role.Button
                    contentDescription = addLabel
                    if (item.inSale > 0) stateDescription = inSale
                },
        shape = RoundedCornerShape(ZanaRadius.lg),
        color = colors.paper,
        border = BorderStroke(ZanaBorder.hairline, if (item.inSale > 0) colors.accent else colors.line),
    ) {
        Box(Modifier.clearAndSetSemantics {}) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(ZanaSpace.compact),
                verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs),
            ) {
                Text(
                    text = item.name,
                    style = type.button,
                    color = colors.ink,
                    modifier = Modifier.padding(end = ZanaItemSize.countBadge),
                )
                item.size?.let { Text(text = it, style = type.note(), color = colors.ink3) }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = price,
                        style = type.button.tabular(),
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                    if (out) {
                        Text(text = stringResource(R.string.finder_out), style = type.note(), color = colors.redInk)
                    }
                }
            }
            if (item.inSale > 0) CountBadge(item.inSale, Modifier.align(Alignment.TopEnd).padding(ZanaSpace.s))
        }
    }
}

@Composable
private fun CountBadge(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    Box(
        modifier =
            modifier
                .defaultMinSize(minWidth = ZanaItemSize.countBadge, minHeight = ZanaItemSize.countBadge)
                .background(colors.ink, RoundedCornerShape(ZanaRadius.pill))
                .padding(horizontal = ZanaItemSize.badgePadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = count.toString(),
            style = ZanaTheme.type.caption.copy(fontWeight = FontWeight.Bold),
            color = colors.paper,
        )
    }
}

/** A list row: name and size, a small line, the price and a square add button. The whole row adds. */
@Composable
fun ItemRow(
    item: FinderItem,
    currency: Currency,
    look: RowLook,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    val out = item.stockLevel == StockLevel.Out
    val price = item.price.format(currency)
    val addLabel = stringResource(R.string.finder_add_description, item.title, price)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = ZanaItemSize.rowMin)
                .alpha(if (out) DIMMED else 1f)
                .clip(RoundedCornerShape(ZanaRadius.snug))
                .background(if (look.active) colors.sel else colors.paper)
                .clickable(role = Role.Button, onClick = onAdd)
                .semantics(mergeDescendants = true) { contentDescription = addLabel }
                .padding(horizontal = ZanaSpace.compact, vertical = ZanaItemSize.rowPadding),
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.compact),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = rowTitle(item, look), style = ZanaTheme.type.body, color = colors.ink)
            rowDetail(item, look.stock)?.let { Text(text = it, style = ZanaTheme.type.note(), color = colors.ink3) }
        }
        PriceColumn(item, price, look.stock == StockPlacement.Right)
        AddSquare(label = if (look.quantity > 1) "+${look.quantity}" else "+", active = look.active)
    }
}

@Composable
private fun PriceColumn(
    item: FinderItem,
    price: String,
    showStock: Boolean,
) {
    val colors = ZanaTheme.colors
    Column(horizontalAlignment = Alignment.End) {
        Text(text = price, style = ZanaTheme.type.bodyStrong.tabular(), color = colors.ink)
        val stock = stockText(item)
        if (showStock && stock != null) {
            val tone =
                when (item.stockLevel) {
                    StockLevel.Out -> colors.redInk
                    StockLevel.Low -> colors.amberInk
                    else -> colors.ink3
                }
            Text(text = stock, style = ZanaTheme.type.note(), color = tone)
        }
    }
}

@Composable
private fun AddSquare(
    label: String,
    active: Boolean,
) {
    val colors = ZanaTheme.colors
    Box(
        modifier =
            Modifier
                .size(ZanaItemSize.addButton)
                .background(if (active) colors.ink else colors.surface2, RoundedCornerShape(ZanaRadius.snug)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = ZanaTheme.type.bodyStrong,
            color = if (active) colors.paper else colors.ink,
        )
    }
}

@Composable
private fun rowTitle(
    item: FinderItem,
    look: RowLook,
): AnnotatedString {
    val colors = ZanaTheme.colors
    val marked = matchRanges(item.name, look.highlight)
    return buildAnnotatedString {
        append(item.name)
        marked.forEach { range ->
            addStyle(SpanStyle(fontWeight = FontWeight.Bold, background = colors.sel), range.first, range.last + 1)
        }
        item.size?.let {
            append(" ")
            withStyle(SpanStyle(color = colors.ink3)) { append(it) }
        }
    }
}

@Composable
private fun rowDetail(
    item: FinderItem,
    placement: StockPlacement,
): String? {
    val stock = if (placement == StockPlacement.InDetail) stockText(item) else null
    return when {
        item.detail != null && stock != null -> stringResource(R.string.finder_join, item.detail, stock)
        else -> item.detail ?: stock
    }
}

@Composable
private fun stockText(item: FinderItem): String? =
    when (item.stockLevel) {
        StockLevel.Untracked -> null
        StockLevel.Out -> stringResource(R.string.finder_out_of_stock)
        else -> stringResource(R.string.finder_left, item.stock ?: 0)
    }
