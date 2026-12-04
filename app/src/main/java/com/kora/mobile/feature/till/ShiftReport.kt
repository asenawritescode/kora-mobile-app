// One composable per card of the report.
@file:Suppress("TooManyFunctions")

package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import kotlin.math.abs

/** A bordered white card of the shift screens; [warn] draws the amber border of a cash difference. */
@Composable
internal fun ReportCard(
    modifier: Modifier = Modifier,
    warn: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.card)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(colors.paper, shape)
                .border(ZanaBorder.hairline, if (warn) colors.amberInk else colors.line, shape)
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
        content = { content() },
    )
}

/** A label on the left and an amount on the right. */
@Composable
internal fun AmountRow(
    label: String,
    amount: String,
    modifier: Modifier = Modifier,
    color: Color = ZanaTheme.colors.ink,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m)) {
        Text(label, style = ZanaTheme.type.body, color = ZanaTheme.colors.ink2, modifier = Modifier.weight(1f))
        Text(amount, style = ZanaTheme.type.body.tabular(), color = color, textAlign = TextAlign.End)
    }
}

/** The Z or X report: title, who and when, then a card for every part the Engine shares. */
@Composable
fun ShiftReport(
    report: ShiftReportUi,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ZanaSpace.m)) {
        Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
            Text(
                text = reportTitle(report),
                style = ZanaTheme.type.title,
                color = ZanaTheme.colors.ink,
                modifier = Modifier.semantics { heading() },
            )
            val line = reportSubtitle(report)
            if (line.isNotEmpty()) Text(line, style = ZanaTheme.type.small, color = ZanaTheme.colors.ink3)
            if (!report.closed) {
                Text(
                    stringResource(R.string.till_report_x_text),
                    style = ZanaTheme.type.small,
                    color = ZanaTheme.colors.ink3,
                )
            }
        }
        report.salesTotal?.let { SalesCard(report, it) }
        if (report.hasAdjustments) AdjustmentsCard(report)
        report.cash?.let { CashCard(it, report.currency, report.closed) }
    }
}

@Composable
private fun reportTitle(report: ShiftReportUi): String =
    when {
        !report.closed -> stringResource(R.string.till_report_x_title)
        report.number != null -> stringResource(R.string.till_report_z_title, report.number)
        else -> stringResource(R.string.till_report_z_title_plain)
    }

@Composable
private fun reportSubtitle(report: ShiftReportUi): String {
    val range =
        when {
            report.from != null && report.to != null ->
                stringResource(R.string.till_report_time_range, report.from, report.to)
            else -> report.from
        }
    return listOfNotNull(report.counter, report.cashier, range)
        .joinToString(stringResource(R.string.till_close_subtitle_separator))
}

@Composable
private fun SalesCard(
    report: ShiftReportUi,
    total: Money,
) {
    ReportCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val label =
                report.salesCount?.let { stringResource(R.string.till_report_sales, it) }
                    ?: stringResource(R.string.till_report_sales_plain)
            Text(label, style = ZanaTheme.type.small, color = ZanaTheme.colors.ink2, modifier = Modifier.weight(1f))
            Text(total.format(report.currency), style = ZanaTheme.type.title.tabular(), color = ZanaTheme.colors.ink)
        }
        report.methods.forEach { AmountRow(it.label.orEmpty(), it.amount.format(report.currency)) }
        report.held?.takeIf { it > 0 }?.let { AmountRow(stringResource(R.string.till_report_held), "$it") }
    }
}

@Composable
private fun AdjustmentsCard(report: ShiftReportUi) {
    val currency = report.currency
    ReportCard {
        report.refunds?.let { refunds ->
            val label =
                if (refunds.label != null) {
                    stringResource(R.string.till_report_refunds_method, refunds.count ?: 0, refunds.label)
                } else {
                    stringResource(R.string.till_report_refunds, refunds.count ?: 0)
                }
            AmountRow(label, takenOff(refunds.amount, currency))
        }
        report.voided?.takeIf { it > 0 }?.let { AmountRow(stringResource(R.string.till_report_voided), "$it") }
        report.payouts.forEach { payout ->
            val label =
                if (payout.label != null) {
                    stringResource(R.string.till_report_payouts, payout.count ?: 0, payout.label)
                } else {
                    stringResource(R.string.till_report_payouts_plain, payout.count ?: 0)
                }
            AmountRow(label, takenOff(payout.amount, currency))
        }
    }
}

private fun takenOff(
    amount: Money,
    currency: Currency,
): String = "− ${amount.format(currency)}"

@Composable
private fun CashCard(
    cash: CashCheck,
    currency: Currency,
    closed: Boolean,
) {
    val difference = cash.difference?.minor ?: 0L
    val colors = ZanaTheme.colors
    ReportCard(warn = difference != 0L) {
        if (closed && cash.difference != null) {
            val title =
                when {
                    difference < 0 -> R.string.till_report_cash_short
                    difference > 0 -> R.string.till_report_cash_over
                    else -> R.string.till_report_cash_matches
                }
            val ink = if (difference == 0L) colors.successInk else colors.amberInk
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(title),
                    style = ZanaTheme.type.subheading,
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                Text(signed(cash.difference, currency), style = ZanaTheme.type.heading.tabular(), color = ink)
            }
            CashDetails(cash, currency)
        } else {
            cash.expected?.let {
                AmountRow(stringResource(R.string.till_report_cash_expected_so_far), it.format(currency))
            }
        }
    }
}

@Composable
private fun CashDetails(
    cash: CashCheck,
    currency: Currency,
) {
    val muted = ZanaTheme.colors.ink2
    val expected = cash.expected
    val counted = cash.counted
    if (expected != null && counted != null) {
        val line = stringResource(R.string.till_report_cash_line, expected.format(currency), counted.format(currency))
        val reason = cash.reason?.let { stringResource(R.string.till_report_cash_reason, it) }
        Text(listOfNotNull(line, reason).joinToString(" "), style = ZanaTheme.type.body, color = muted)
    }
    val left = cash.left?.let { stringResource(R.string.till_report_left, it.format(currency)) }
    val safe = cash.toSafe?.let { stringResource(R.string.till_report_safe, it.format(currency)) }
    val parts = listOfNotNull(left, safe).joinToString(". ")
    if (parts.isNotEmpty()) Text("$parts.", style = ZanaTheme.type.body, color = muted)
}

/** The signed amount: a minus (or plus) sign before the money. */
internal fun signed(
    amount: Money?,
    currency: Currency,
): String {
    if (amount == null) return ""
    val sign =
        when {
            amount.minor < 0 -> "− "
            amount.minor > 0 -> "+ "
            else -> ""
        }
    return sign + Money(abs(amount.minor)).format(currency)
}

/** The success pill above a Z report: when the till closed and which report was saved. */
@Composable
fun ReportClosedNotice(
    report: ShiftReportUi,
    time: String,
    modifier: Modifier = Modifier,
) {
    val text =
        report.number?.let { stringResource(R.string.till_report_closed_text, it) }
            ?: stringResource(R.string.till_report_closed_text_plain)
    ZanaAlert(
        title = stringResource(R.string.till_report_closed_title, time),
        message = text,
        modifier = modifier,
        tone = ZanaAlertTone.Success,
    )
}
