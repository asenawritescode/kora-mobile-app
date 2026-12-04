package com.kora.mobile.feature.till

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.kora.mobile.R
import com.kora.mobile.data.textOrNull
import com.kora.mobile.design.components.ZanaSheet
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.ZanaTillSize
import com.kora.mobile.design.theme.zanaKeyFocus
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.till.TillContract
import org.json.JSONObject
import java.time.Clock
import java.time.format.DateTimeFormatter

/** The rows the till menu can list. */
enum class TillMenuItem { Cash, Refund, Held, Waiting, Report, Close }

/**
 * The rows to show: one per feature whose operation the Engine publishes to this user and that the till has a
 * screen for ([handled]). A feature without its operation never shows, so the menu has no dead rows.
 */
fun tillMenuItems(
    contract: TillContract,
    cashAvailable: Boolean,
    handled: Set<TillMenuItem>,
): List<TillMenuItem> =
    listOfNotNull(
        TillMenuItem.Cash.takeIf { cashAvailable },
        TillMenuItem.Refund.takeIf { contract.operations.returnSale != null },
        TillMenuItem.Held.takeIf { contract.operations.holdSale != null && contract.heldSales != null },
        TillMenuItem.Waiting,
        TillMenuItem.Report.takeIf { contract.shiftSummary != null || contract.expectedCash != null },
        TillMenuItem.Close.takeIf { contract.operations.close != null },
    ).filter { it in handled }

/** The shift summary above the rows. Each part is null when the session row does not carry it. */
data class TillMenuSummary(
    val since: String?,
    val cashierName: String?,
    val openingFloat: String?,
)

/** Reads the summary from the open session row: when it was created (local time) and the opening float. */
fun tillMenuSummary(
    session: JSONObject,
    cashierName: String?,
    currency: Currency,
    clock: Clock,
): TillMenuSummary {
    val created = session.textOrNull("creation")?.let { localTime(it, clock) }
    val since = created?.format(DateTimeFormatter.ofPattern("HH:mm"))
    val float = session.textOrNull("opening_float")?.let { Money(minorOf(it, currency)).format(currency) }
    return TillMenuSummary(since, cashierName?.takeIf { it.isNotBlank() }, float)
}

/** What the cashier can do from the menu. A row whose item is not in the list never calls its action. */
class TillMenuActions(
    val onDismiss: () -> Unit,
    val onCash: () -> Unit = {},
    val onRefund: () -> Unit = {},
    val onHeld: () -> Unit = {},
    val onWaiting: () -> Unit = {},
    val onReport: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** The till menu as a bottom sheet over the till. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TillMenu(
    summary: TillMenuSummary,
    items: List<TillMenuItem>,
    actions: TillMenuActions,
    heldCount: Int? = null,
    waitingCount: Int = 0,
    closeBlocked: Boolean = false,
) {
    ZanaSheet(
        title = menuTitle(summary),
        closeLabel = stringResource(R.string.till_menu_close_sheet),
        onDismiss = actions.onDismiss,
    ) {
        TillMenuContent(summary, items, actions, heldCount, waitingCount, closeBlocked)
    }
}

@Composable
private fun menuTitle(summary: TillMenuSummary): String {
    val since = summary.since ?: return stringResource(R.string.till_menu_title)
    return stringResource(R.string.till_menu_title_since, since)
}

/** The sheet body: who, the float, then the rows; "Close till" sits apart below a divider. */
@Composable
internal fun ColumnScope.TillMenuContent(
    summary: TillMenuSummary,
    items: List<TillMenuItem>,
    actions: TillMenuActions,
    heldCount: Int? = null,
    waitingCount: Int = 0,
    closeBlocked: Boolean = false,
) {
    val colors = ZanaTheme.colors
    val float = summary.openingFloat?.let { stringResource(R.string.till_menu_summary_float, it) }
    val separator = stringResource(R.string.till_menu_summary_separator)
    val details = listOfNotNull(summary.cashierName, float).joinToString(separator)
    if (details.isNotEmpty()) Text(details, style = ZanaTheme.type.small, color = colors.ink3)
    Column(Modifier.padding(bottom = ZanaSpace.s)) {
        HorizontalDivider(thickness = ZanaBorder.hairline, color = colors.lineFaint)
        items.filter { it != TillMenuItem.Close }.forEach { MenuRow(it, actions, heldCount, waitingCount) }
        if (TillMenuItem.Close in items) {
            HorizontalDivider(Modifier.padding(vertical = ZanaSpace.xs), ZanaBorder.hairline, colors.lineFaint)
            MenuRow(TillMenuItem.Close, actions, heldCount, waitingCount, closeBlocked)
        }
    }
}

@Composable
private fun MenuRow(
    item: TillMenuItem,
    actions: TillMenuActions,
    heldCount: Int?,
    waitingCount: Int,
    blocked: Boolean = false,
) {
    val close = item == TillMenuItem.Close
    val (label, shown) = menuText(item, heldCount, waitingCount)
    val hint = if (blocked) stringResource(R.string.till_menu_close_blocked_hint) else shown
    val ink = if (blocked) ZanaTheme.colors.ink3 else ZanaTheme.colors.ink
    val onClick =
        when (item) {
            TillMenuItem.Cash -> actions.onCash
            TillMenuItem.Refund -> actions.onRefund
            TillMenuItem.Held -> actions.onHeld
            TillMenuItem.Waiting -> actions.onWaiting
            TillMenuItem.Report -> actions.onReport
            TillMenuItem.Close -> actions.onClose
        }
    val shape = RoundedCornerShape(ZanaRadius.snug)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = if (close) ZanaTillSize.menuCloseRow else ZanaSize.touch)
                .zanaKeyFocus(ZanaRadius.snug)
                .clip(shape)
                .clickable(enabled = !blocked, role = Role.Button, onClick = onClick)
                .padding(horizontal = ZanaSpace.compact),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Glyph(menuIcon(item))
        Column(Modifier.weight(1f)) {
            val weight = if (close) FontWeight.Bold else FontWeight.Medium
            Text(label, style = ZanaTheme.type.body.copy(fontWeight = weight), color = ink)
            hint?.let { Text(it, style = ZanaTheme.type.caption, color = ZanaTheme.colors.ink3) }
        }
    }
}

@Composable
private fun heldLabel(count: Int?): String =
    if (count == null) stringResource(R.string.till_menu_held) else stringResource(R.string.held_menu, count)

@Composable
private fun menuText(
    item: TillMenuItem,
    heldCount: Int?,
    waitingCount: Int,
): Pair<String, String?> =
    when (item) {
        TillMenuItem.Cash ->
            stringResource(R.string.till_menu_cash) to stringResource(R.string.till_menu_cash_hint)
        TillMenuItem.Refund -> stringResource(R.string.till_menu_refund) to null
        TillMenuItem.Report ->
            stringResource(R.string.till_report_menu) to stringResource(R.string.till_report_menu_hint)
        TillMenuItem.Held -> heldLabel(heldCount) to stringResource(R.string.till_menu_held_hint)
        TillMenuItem.Waiting ->
            stringResource(R.string.waiting_sales_menu) to
                pluralStringResource(R.plurals.waiting_sales_menu_hint, waitingCount, waitingCount)
        TillMenuItem.Close ->
            stringResource(R.string.till_menu_close) to stringResource(R.string.till_menu_close_hint)
    }

private fun menuIcon(item: TillMenuItem): ImageVector =
    when (item) {
        TillMenuItem.Cash -> Icons.Outlined.Payments
        TillMenuItem.Refund -> Icons.Outlined.Replay
        TillMenuItem.Held -> Icons.AutoMirrored.Outlined.List
        TillMenuItem.Waiting -> Icons.Outlined.Schedule
        TillMenuItem.Report -> Icons.Outlined.Assessment
        TillMenuItem.Close -> Icons.Outlined.Lock
    }
