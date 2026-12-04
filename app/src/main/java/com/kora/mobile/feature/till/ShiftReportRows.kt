// One small function per part of the report.
@file:Suppress("TooManyFunctions")

package com.kora.mobile.feature.till

import com.kora.mobile.data.textOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import org.json.JSONObject
import java.time.Clock
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** What each report query answered. A null part is not published to this user, or could not be read. */
data class ReportRows(
    val header: JSONObject? = null,
    val closed: JSONObject? = null,
    val totals: List<JSONObject>? = null,
    val sales: JSONObject? = null,
    val payouts: List<JSONObject>? = null,
    val methods: List<JSONObject>? = null,
    val refunds: List<JSONObject>? = null,
    val expected: JSONObject? = null,
    /** The shown name of the counter the till is on, when the Engine lists it. */
    val counter: String? = null,
)

/** One line of the report: a method or a reason ([label]), how many and how much. */
data class ReportLine(
    val label: String?,
    val count: Int?,
    val amount: Money,
)

enum class ExpectedKind { Float, Sales, Refunds, PayOuts, PayIns }

/** One term of how the till works out the cash it expects in the drawer. */
data class ExpectedTerm(
    val kind: ExpectedKind,
    val count: Int?,
    val amount: Money,
)

/**
 * The cash check: what the till expects, what was [counted], their [difference] (counted minus expected), and the
 * rest of the reconciliation. Every part is null when the Engine does not send it.
 */
data class CashCheck(
    val expected: Money? = null,
    val counted: Money? = null,
    val reason: String? = null,
    val left: Money? = null,
    val toSafe: Money? = null,
    val terms: List<ExpectedTerm> = emptyList(),
) {
    val difference: Money?
        get() = if (expected != null && counted != null) Money(counted.minor - expected.minor) else null
}

/** The X or Z report as the screen draws it; a part the Engine does not publish is null or empty and is not drawn. */
data class ShiftReportUi(
    val currency: Currency,
    val closed: Boolean,
    val number: String? = null,
    val counter: String? = null,
    val cashier: String? = null,
    val from: String? = null,
    val to: String? = null,
    val salesCount: Int? = null,
    val salesTotal: Money? = null,
    val methods: List<ReportLine> = emptyList(),
    val refunds: ReportLine? = null,
    val voided: Int? = null,
    val held: Int? = null,
    val payouts: List<ReportLine> = emptyList(),
    val cash: CashCheck? = null,
) {
    val hasAdjustments: Boolean get() = refunds != null || (voided ?: 0) > 0 || payouts.isNotEmpty()
    val isEmpty: Boolean get() = salesTotal == null && !hasAdjustments && cash == null
}

private const val COUNT = "sale_count"
private const val TOTAL = "total"

private fun JSONObject.minor(
    field: String,
    currency: Currency,
): Money? = textOrNull(field)?.let { Money(minorOf(it, currency)) }

private fun JSONObject.count(field: String): Int? = textOrNull(field)?.toBigDecimalOrNull()?.toInt()

private fun List<JSONObject>.byStatus(status: String): List<JSONObject> = filter { it.textOrNull("status") == status }

/** How many sales the shift has taken so far, from the totals by status. */
fun paidSalesCount(totals: List<JSONObject>): Int = totals.byStatus("Paid").sumCount(COUNT)

private fun List<JSONObject>.sumCount(field: String): Int = sumOf { it.count(field) ?: 0 }

private fun List<JSONObject>.sumMoney(
    field: String,
    currency: Currency,
): Money = Money(sumOf { it.minor(field, currency)?.minor ?: 0L })

/** The cash the till expects, with the terms it adds up from; each term is listed only when the row carries it. */
fun expectedTerms(
    row: JSONObject,
    currency: Currency,
): List<ExpectedTerm> =
    listOfNotNull(
        row.minor("opening_float", currency)?.let { ExpectedTerm(ExpectedKind.Float, null, it) },
        term(row, ExpectedKind.Sales, "cash_sale", currency),
        term(row, ExpectedKind.Refunds, "cash_refund", currency),
        term(row, ExpectedKind.PayOuts, "payout", currency),
        term(row, ExpectedKind.PayIns, "payin", currency),
    )

private fun term(
    row: JSONObject,
    kind: ExpectedKind,
    prefix: String,
    currency: Currency,
): ExpectedTerm? = row.minor("${prefix}_total", currency)?.let { ExpectedTerm(kind, row.count("${prefix}_count"), it) }

/** The cash check before the till is closed: what it expects, [counted] and the pieces of the expectation. */
fun cashCheckOf(
    expected: JSONObject?,
    counted: Money,
    currency: Currency,
): CashCheck =
    CashCheck(
        expected = expected?.minor("expected_cash", currency),
        counted = counted,
        terms = expected?.let { expectedTerms(it, currency) }.orEmpty(),
    )

/** The report from what the queries answered. [cashier] fills in when the header carries no name. */
fun buildReport(
    rows: ReportRows,
    currency: Currency,
    cashier: String?,
    clock: Clock,
): ShiftReportUi {
    val closedRow = rows.closed
    val head = closedRow ?: rows.header
    val time = DateTimeFormatter.ofPattern("HH:mm")
    val from = head?.textOrNull("creation")?.let { localTime(it, clock) }?.format(time)
    val to = closedRow?.textOrNull("closed_at")?.let { localTime(it, clock) }?.format(time)
    val totals = rows.totals
    val paid = totals?.byStatus("Paid")
    val (salesCount, salesTotal) = salesOf(paid, rows.sales, currency)
    val given = rows.refunds
    val returned = totals?.byStatus("Return")
    val refunds =
        when {
            !given.isNullOrEmpty() -> given.toLine(currency, "payment_count")
            !returned.isNullOrEmpty() ->
                ReportLine(null, returned.sumCount(COUNT), returned.sumMoney(TOTAL, currency).abs())
            else -> null
        }
    return ShiftReportUi(
        currency = currency,
        closed = closedRow != null,
        number = closedRow?.textOrNull("z_number"),
        counter = rows.counter,
        cashier = head?.textOrNull("cashier_name") ?: cashier,
        from = from,
        to = to,
        salesCount = salesCount,
        salesTotal = salesTotal,
        methods = rows.methods.orEmpty().map { it.line(currency, "payment_count", "method") },
        refunds = refunds,
        voided = totals?.byStatus("Void")?.sumCount(COUNT),
        held = totals?.byStatus("Held")?.sumCount(COUNT),
        payouts = rows.payouts.orEmpty().map { it.line(currency, "payout_count", "reason") },
        cash = cashOf(rows, currency),
    )
}

private fun salesOf(
    paid: List<JSONObject>?,
    row: JSONObject?,
    currency: Currency,
): Pair<Int?, Money?> =
    when {
        !paid.isNullOrEmpty() -> paid.sumCount(COUNT) to paid.sumMoney(TOTAL, currency)
        row != null -> row.count(COUNT) to row.minor("gross", currency)
        paid != null -> 0 to Money(0)
        else -> null to null
    }

private fun Money.abs() = Money(abs(minor))

private fun JSONObject.line(
    currency: Currency,
    countField: String,
    labelField: String,
) = ReportLine(textOrNull(labelField), count(countField), minor(TOTAL, currency)?.abs() ?: Money(0))

private fun List<JSONObject>.toLine(
    currency: Currency,
    countField: String,
): ReportLine {
    val label = mapNotNull { it.textOrNull("method") }.singleOrNull()
    return ReportLine(label, sumCount(countField), sumMoney(TOTAL, currency).abs())
}

/** The cash check of a closed session from its Z row; before the close, only what the till expects so far. */
private fun cashOf(
    rows: ReportRows,
    currency: Currency,
): CashCheck? {
    val z = rows.closed
    val terms = rows.expected?.let { expectedTerms(it, currency) }.orEmpty()
    if (z == null) {
        val expected = rows.expected?.minor("expected_cash", currency) ?: return null
        return CashCheck(expected = expected, terms = terms)
    }
    return CashCheck(
        expected = z.minor("expected_cash", currency),
        counted = z.minor("closing_count", currency),
        reason = z.textOrNull("difference_reason"),
        left = z.minor("left_in_drawer", currency),
        toSafe = z.minor("taken_out", currency),
        terms = terms,
    )
}
