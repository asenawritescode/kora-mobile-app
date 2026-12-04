package com.kora.mobile.feature.till

import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.data.NotificationsRepository
import com.kora.mobile.data.TillRepository
import com.kora.mobile.data.textOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.CashierApprovals
import com.kora.mobile.domain.till.Direction
import com.kora.mobile.domain.till.QueryRef
import com.kora.mobile.domain.till.TillContract
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime

private const val NETWORK_ERROR = "network_error"

/** What a read of the pay-out requests came back with. These reads are never served from a saved copy. */
sealed interface RequestsRead {
    data class Rows(
        val rows: List<JSONObject>,
    ) : RequestsRead

    /** The Engine could not be reached. */
    data object NeedsConnection : RequestsRead

    /** The Engine answered with an error, or does not publish the query. */
    data object Failed : RequestsRead
}

/** Reads the current rows of one published query. */
fun interface RequestsSource {
    suspend fun read(): RequestsRead
}

/** [RequestsSource] over the till repository: one online read of [query] with [input]; nothing is cached. */
class RepositoryRequestsSource(
    private val repository: TillRepository,
    private val scope: Scope,
    private val catalog: EngineApplicationCatalog,
    private val query: QueryRef,
    private val input: JSONObject = JSONObject(),
) : RequestsSource {
    override suspend fun read(): RequestsRead =
        try {
            repository.page(scope, catalog, query, input)?.let { RequestsRead.Rows(it.rows) } ?: RequestsRead.Failed
        } catch (error: CancellationException) {
            throw error
        } catch (error: KoraError) {
            if (error.code == NETWORK_ERROR) RequestsRead.NeedsConnection else RequestsRead.Failed
        }
}

/** Where a pay-out request stands. [Other] is a word this app does not know; the row is shown without a result. */
enum class RequestStatus {
    Waiting,
    Approved,
    Declined,
    Cancelled,
    Other,
    ;

    companion object {
        fun of(text: String?): RequestStatus =
            entries.firstOrNull { it != Other && it.name.equals(text, ignoreCase = true) } ?: Other
    }
}

/** One of the cashier's own pay-out requests, as the till shows it. */
data class PayOutRequest(
    val id: String,
    val amount: Money,
    val reason: String,
    val note: String?,
    val status: RequestStatus,
    /** Who answered, when the Engine publishes the name; null otherwise. */
    val decidedBy: String?,
    val decisionNote: String?,
)

/** A request waiting for the owner or a manager. [waitedMinutes] is null when the row has no readable time. */
data class WaitingPayOut(
    val id: String,
    val amount: Money,
    val reason: String,
    val note: String?,
    val cashier: String?,
    val register: String?,
    val waitedMinutes: Long?,
)

private fun JSONObject.moneyOrNull(
    field: String,
    currency: Currency,
): Money? = textOrNull(field)?.let { Money(minorOf(it, currency)) }

/** The request in a `pay_out_requests` row, or null when the row has no name, amount or reason. */
internal fun payOutRequestOf(
    row: JSONObject,
    currency: Currency,
): PayOutRequest? {
    val id = row.textOrNull("name")
    val amount = row.moneyOrNull("amount", currency)
    val reason = row.textOrNull("reason")
    if (id == null || amount == null || reason == null) return null
    return PayOutRequest(
        id = id,
        amount = amount,
        reason = reason,
        note = row.textOrNull("note"),
        status = RequestStatus.of(row.textOrNull("status")),
        decidedBy = row.textOrNull("decided_by_name"),
        decisionNote = row.textOrNull("decision_note"),
    )
}

/** The request in a `waiting_pay_outs` row, or null when the row has no name, amount or reason. */
internal fun waitingPayOutOf(
    row: JSONObject,
    currency: Currency,
    clock: Clock,
): WaitingPayOut? {
    val id = row.textOrNull("name")
    val amount = row.moneyOrNull("amount", currency)
    val reason = row.textOrNull("reason")
    if (id == null || amount == null || reason == null) return null
    val since = row.textOrNull("creation")?.let { localTime(it, clock) }
    val waited = since?.let { Duration.between(it, LocalDateTime.now(clock)).toMinutes().coerceAtLeast(0) }
    return WaitingPayOut(
        id = id,
        amount = amount,
        reason = reason,
        note = row.textOrNull("note"),
        cashier = row.textOrNull("cashier_name"),
        register = row.textOrNull("register"),
        waitedMinutes = waited,
    )
}

/**
 * The cashier's way to ask for a pay-out over the limit, or null when the Engine does not publish asking, the
 * requests query or a pay-out to ask for. The requests are read for the till session the pay-out belongs to.
 */
internal fun approvalPartsOf(
    repository: TillRepository,
    scope: Scope,
    catalog: EngineApplicationCatalog,
    contract: TillContract,
    options: List<CashOption>,
): ApprovalParts? {
    val approvals = CashierApprovals.resolve(catalog, contract)
    val out = options.firstOrNull { it.direction == Direction.Out }
    val input = approvals?.requests?.inputs?.singleOrNull()
    if (approvals == null || out == null || input != out.movement.sessionField) return null
    val source =
        RepositoryRequestsSource(
            repository,
            scope,
            catalog,
            approvals.requests,
            JSONObject().put(input, out.session),
        )
    return ApprovalParts(CashOption(Direction.Out, approvals.ask, out.session), approvals.cancel, source)
}

/** The id of the newest notification each time it changes: the signal to read the requests again. Never a timer. */
internal fun newestNotice(
    notifications: NotificationsRepository,
    scope: Scope,
): Flow<String?> = notifications.observe(scope).map { it.firstOrNull()?.id }.distinctUntilChanged()
