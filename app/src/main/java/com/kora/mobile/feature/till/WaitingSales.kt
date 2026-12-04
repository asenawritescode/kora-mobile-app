// The file is named for the list it draws; the sale row model is its only other type.
@file:Suppress("MatchingDeclarationName")

package com.kora.mobile.feature.till

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaSyncMarker
import com.kora.mobile.design.components.ZanaSyncState
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money

/** One sale saved on this phone: its number, what it came to, and whether the Engine has it yet. */
data class WaitingSale(
    val number: String,
    val amount: Money,
    val currency: Currency,
    val state: ZanaSyncState,
)

/** The sales still on this phone (or just sent), each with its number, amount and sync marker. */
@Composable
fun WaitingSales(
    sales: List<WaitingSale>,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        items(sales) { sale -> WaitingSaleRow(sale) }
    }
}

@Composable
private fun WaitingSaleRow(sale: WaitingSale) {
    val marker =
        when (sale.state) {
            ZanaSyncState.Waiting -> stringResource(R.string.waiting_sales_marker_waiting)
            ZanaSyncState.Sent -> stringResource(R.string.waiting_sales_marker_sent)
        }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = ZanaSpace.s).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = sale.number, style = ZanaTheme.type.body, color = ZanaTheme.colors.ink)
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = sale.amount.format(sale.currency),
                style = ZanaTheme.type.body.tabular(),
                color = ZanaTheme.colors.ink,
            )
            ZanaSyncMarker(state = sale.state, label = marker)
        }
    }
}
