// The file is named for the list it draws; the sale row model is its only other type.
@file:Suppress("MatchingDeclarationName")

package com.kora.mobile.feature.till

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.kora.mobile.R
import com.kora.mobile.data.QueueState
import com.kora.mobile.data.QueueStatus
import com.kora.mobile.design.components.ZanaSheet
import com.kora.mobile.design.components.ZanaSyncMarker
import com.kora.mobile.design.components.ZanaSyncState
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money

/**
 * One saved change on this phone and whether the Engine has it yet. A sale has its [number] and [amount]; a change
 * that is not a sale has neither and shows as a plain "1 change".
 */
data class WaitingSale(
    val number: String?,
    val amount: Money?,
    val currency: Currency,
    val state: ZanaSyncState,
)

/**
 * The rows for the saved changes in [queue]: refused ones first, then waiting ones, newest first, then the last few
 * that went through. A sent change without display data is not worth a row. Nothing here reads an encrypted input.
 */
fun waitingSales(
    queue: QueueState,
    workspace: Currency,
): List<WaitingSale> {
    val rows =
        queue.writes.asReversed().mapNotNull { write ->
            val display = write.display
            val state =
                when (write.status) {
                    QueueStatus.Waiting -> ZanaSyncState.Waiting
                    QueueStatus.NeedsReview -> ZanaSyncState.Failed
                    QueueStatus.Done -> ZanaSyncState.Sent.takeIf { display != null }
                } ?: return@mapNotNull null
            val currency = display?.currencyCode?.let { currencyOf(it, workspace) } ?: workspace
            WaitingSale(display?.number, display?.let { Money(it.totalMinor) }, currency, state)
        }
    val (sent, open) = rows.partition { it.state == ZanaSyncState.Sent }
    return open.sortedBy { it.state != ZanaSyncState.Failed } + sent.take(SENT_SHOWN)
}

private fun currencyOf(
    code: String,
    workspace: Currency,
) = if (code.isEmpty() || code == workspace.code) workspace else Currency(code, workspace.decimals)

private const val SENT_SHOWN = 3

/** How many of the saved changes are not yet through: waiting or refused. */
val QueueState.unsent: Int get() = waiting + needsReview

/** The saved sales as a sheet over the page; [sales] comes from [waitingSales]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaitingSalesSheet(
    sales: List<WaitingSale>,
    onDismiss: () -> Unit,
) {
    ZanaSheet(
        title = stringResource(R.string.waiting_sales_title),
        closeLabel = stringResource(R.string.waiting_sales_close),
        onDismiss = onDismiss,
    ) {
        WaitingSalesBody(sales)
    }
}

/** The sheet body: the rows, then the note that the till stays open for sales. */
@Composable
internal fun ColumnScope.WaitingSalesBody(sales: List<WaitingSale>) {
    if (sales.isEmpty()) {
        Text(
            text = stringResource(R.string.waiting_sales_empty),
            style = ZanaTheme.type.body,
            color = ZanaTheme.colors.ink2,
        )
    } else {
        WaitingSales(sales)
    }
    Text(
        text = stringResource(R.string.waiting_sales_note),
        style = ZanaTheme.type.small,
        color = ZanaTheme.colors.ink3,
        modifier = Modifier.padding(vertical = ZanaSpace.m),
    )
}

/** The saved changes (or just sent), each with its number, amount and sync marker. */
@Composable
fun WaitingSales(
    sales: List<WaitingSale>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        sales.forEach { sale -> WaitingSaleRow(sale) }
    }
}

@Composable
private fun WaitingSaleRow(sale: WaitingSale) {
    val marker =
        when (sale.state) {
            ZanaSyncState.Waiting -> stringResource(R.string.waiting_sales_marker_waiting)
            ZanaSyncState.Sent -> stringResource(R.string.waiting_sales_marker_sent)
            ZanaSyncState.Failed -> stringResource(R.string.waiting_sales_marker_failed)
        }
    val shape = RoundedCornerShape(ZanaRadius.snug)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .border(ZanaBorder.hairline, ZanaTheme.colors.line, shape)
                .padding(horizontal = ZanaSpace.compact, vertical = ZanaSpace.s)
                .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        val bold = ZanaTheme.type.body.copy(fontWeight = FontWeight.Bold)
        if (sale.number == null) {
            Text(
                text = stringResource(R.string.waiting_sales_one_change),
                style = bold,
                color = ZanaTheme.colors.ink,
                modifier = Modifier.weight(1f),
            )
        } else {
            Text(text = sale.number, style = bold, color = ZanaTheme.colors.ink, modifier = Modifier.weight(1f))
        }
        sale.amount?.let {
            Text(text = it.format(sale.currency), style = ZanaTheme.type.body.tabular(), color = ZanaTheme.colors.ink)
        }
        ZanaSyncMarker(state = sale.state, label = marker)
    }
}
