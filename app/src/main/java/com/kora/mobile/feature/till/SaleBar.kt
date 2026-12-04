package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.kora.mobile.R
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.ZanaTillSize
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.till.Cart

/** Units in the sale: the sum of every line's quantity ("6 items" for 2 + 1 + 3). */
val Cart.itemCount: Int get() = lines.sumOf { it.quantity }

/**
 * The bar at the bottom of the till while a sale is open: "6 items · total · Review ›" in paper on an ink pill.
 * Tapping it opens the sale sheet. With nothing in the sale the bar is drawn the same but does nothing.
 */
@Composable
fun SaleBar(
    itemCount: Int,
    total: Money,
    currency: Currency,
    onReview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaTillSize.saleBarRadius)
    val count = pluralStringResource(R.plurals.till_sale_items, itemCount, itemCount)
    val amount = total.format(currency)
    val summary = stringResource(R.string.till_sale_bar_description, count, amount)
    val style = ZanaTheme.type.bodyStrong.tabular()
    Column(modifier = modifier.fillMaxWidth().background(colors.paper)) {
        HorizontalDivider(thickness = ZanaBorder.hairline, color = colors.line)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZanaSpace.m, vertical = ZanaTillSize.saleBarStripPadding)
                    .height(ZanaTillSize.saleBarHeight)
                    .shadow(ZanaTillSize.saleBarShadow, shape, ambientColor = colors.shade3, spotColor = colors.shade3)
                    .clip(shape)
                    .background(colors.ink)
                    .clickable(enabled = itemCount > 0, role = Role.Button, onClick = onReview)
                    .semantics { contentDescription = summary }
                    .padding(horizontal = ZanaSpace.l),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = count, style = style, color = colors.paper, maxLines = 1)
            Text(text = amount, style = style, color = colors.paper, maxLines = 1)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ZanaSpace.xs),
            ) {
                Text(
                    text = stringResource(R.string.till_sale_bar_review),
                    style = style,
                    color = colors.paper,
                    maxLines = 1,
                )
                Glyph(Icons.AutoMirrored.Filled.KeyboardArrowRight, size = ZanaSize.iconSmall, tint = colors.paper)
            }
        }
    }
}
