package com.kora.mobile.feature.till

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.newIntentKey
import com.kora.mobile.data.textOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One line of a held sale: the item's key and how many. */
data class HeldLine(
    val itemKey: String,
    val quantity: Int,
)

/** One held sale as the list shows it. [summary] is null until its lines have been read. */
data class HeldSale(
    val sale: String,
    val title: String,
    val total: Money,
    val heldAt: String?,
    val heldBy: String?,
    val summary: String?,
)

/** What went wrong in the held list; the cashier keeps the list and may try again. */
sealed interface HeldProblem {
    /** The held sales, or the lines of one, could not be read. */
    data object CannotLoad : HeldProblem

    /** The sale could not be saved on the device. */
    data object CannotSave : HeldProblem

    /** The action needs the Engine and it could not be reached. */
    data object NeedsConnection : HeldProblem

    /** The Engine refused; [message] is its own text, empty when it gave none. */
    data class Refused(
        val message: String,
    ) : HeldProblem

    /** Items of the held sale are no longer in the catalogue. */
    data class ItemsGone(
        val names: List<String>,
    ) : HeldProblem
}

/** A one-time toast of the held list. */
sealed interface HeldMessage {
    /** [swapped] is the number of the open sale that was held to make room, if there was one. */
    data class Recalled(
        val title: String,
        val swapped: String?,
        val short: List<String>,
    ) : HeldMessage

    data class Deleted(
        val sale: String,
    ) : HeldMessage
}

/** Everything the held list draws. [limit] is how many sales one till may hold. */
data class HeldSalesState(
    val currency: Currency,
    val limit: Int,
    val open: Boolean = false,
    val loading: Boolean = true,
    val sales: List<HeldSale> = emptyList(),
    val busy: Boolean = false,
    val problem: HeldProblem? = null,
    val message: HeldMessage? = null,
    val offline: Boolean = false,
    /** False when the Engine publishes no delete for this user: the button is then not drawn. */
    val deleteOffered: Boolean = true,
) {
    val count: Int get() = sales.size
}

/** What the cashier can do in the held list. */
data class HeldSalesActions(
    val onClose: () -> Unit,
    val onRecall: (sale: String) -> Unit,
    val onDelete: (sale: String) -> Unit,
    val onMessageShown: () -> Unit,
)

/** The held list with what it does: [state] to draw and [actions] to call. */
data class HeldSalesUi(
    val state: HeldSalesState,
    val actions: HeldSalesActions,
    val onOpen: () -> Unit,
)

/** How the open sale took a recalled one. */
sealed interface RecallResult {
    /** The held sale is now the open sale. [swapped] is the number of the sale held to make room, if any. */
    data class Recalled(
        val swapped: String?,
        val short: List<String>,
    ) : RecallResult

    /** The Engine refused to hold the open sale first, so nothing changed. */
    data class Refused(
        val message: String,
    ) : RecallResult

    data class ItemsGone(
        val names: List<String>,
    ) : RecallResult

    data object NeedsConnection : RecallResult

    data object NotSaved : RecallResult
}

/** The till's open sale, as the held list needs it. */
interface SaleRecall {
    /** The number of the open sale, or null when there is none. */
    fun openSale(): String?

    /** The name of the item with [key], or null when the catalogue has no such item. */
    fun itemName(key: String): String?

    /** Makes [sale] the open sale. A sale with lines is held first, so nothing is lost. */
    suspend fun recall(
        sale: HeldSale,
        lines: List<HeldLine>,
    ): RecallResult
}

/** Reads held-sale rows through the fields the held and line queries publish. */
internal class HeldRows(
    private val currency: Currency,
    private val zone: ZoneId,
) {
    fun sale(
        row: JSONObject,
        summary: String?,
    ): HeldSale? {
        val sale = row.textOrNull("name") ?: return null
        val at = row.textOrNull("held_at")?.let(::instant)
        val time = at?.let { TIME.format(it.atZone(zone)) }
        val total = row.textOrNull("total")?.let(currency::minorUnits) ?: Money(0)
        return HeldSale(
            sale = sale,
            title = row.textOrNull("held_name") ?: time ?: sale,
            total = total,
            heldAt = at?.let { CLOCK.format(it.atZone(zone)) },
            heldBy = row.textOrNull("held_by"),
            summary = summary,
        )
    }

    fun line(row: JSONObject): HeldLine? {
        val key = row.textOrNull("item") ?: return null
        val quantity = row.textOrNull("quantity")?.toBigDecimalOrNull()?.toInt() ?: return null
        return if (quantity >= 1) HeldLine(key, quantity) else null
    }

    /** The Engine sends an ISO instant, or a plain `yyyy-MM-dd HH:mm:ss` datetime in UTC. */
    private fun instant(text: String): Instant? =
        runCatching { Instant.parse(text) }.getOrNull()
            ?: runCatching { LocalDateTime.parse(text.replace(' ', 'T')).toInstant(ZoneOffset.UTC) }.getOrNull()

    private companion object {
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)
        val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    }
}

/**
 * The held list: reads the sales held on this till, recalls one into the open sale and deletes one. The lines of
 * every held sale are read once the list is in, so the rows show them and a recall also works offline.
 */
class HeldSalesViewModel(
    private val desk: HeldDesk,
    private val target: SaleRecall,
    currency: Currency,
    limit: Int,
    zone: ZoneId = ZoneId.systemDefault(),
    deleteOffered: Boolean = true,
) : ViewModel() {
    private val rows = HeldRows(currency, zone)
    private var loaded: List<JSONObject> = emptyList()
    private val lines = HashMap<String, List<HeldLine>>()
    private val gone = HashSet<String>()

    private val mutable = MutableStateFlow(HeldSalesState(currency, limit, deleteOffered = deleteOffered))
    val state: StateFlow<HeldSalesState> = mutable.asStateFlow()

    init {
        reload()
    }

    fun onOpen() {
        mutable.update { it.copy(open = true, problem = null) }
        reload()
    }

    fun onClose() = mutable.update { it.copy(open = false, problem = null) }

    fun onMessageShown() = mutable.update { it.copy(message = null) }

    /** Reads the list again, then the lines of each sale not yet read. */
    fun reload() {
        viewModelScope.launch {
            val load = desk.held()
            if (load == null) {
                mutable.update { it.copy(loading = false, problem = if (it.open) HeldProblem.CannotLoad else null) }
                return@launch
            }
            loaded = load.rows
            mutable.update { publish(it.copy(loading = false, offline = load.fromCache)) }
            val unread = load.rows.mapNotNull { it.textOrNull("name") }.filter { it !in lines }
            for (name in unread) {
                desk.lines(name)?.let { read -> lines[name] = read.mapNotNull(rows::line) }
                mutable.update(::publish)
            }
        }
    }

    fun onRecall(sale: String) {
        val held = state.value.sales.firstOrNull { it.sale == sale } ?: return
        if (state.value.busy) return
        mutable.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            val read = lines[sale] ?: desk.lines(sale)?.mapNotNull(rows::line)?.also { lines[sale] = it }
            if (read.isNullOrEmpty()) {
                mutable.update { it.copy(busy = false, problem = HeldProblem.CannotLoad) }
                return@launch
            }
            when (val result = target.recall(held, read)) {
                is RecallResult.Recalled -> {
                    val message = HeldMessage.Recalled(held.title, result.swapped, result.short)
                    mutable.update { publish(it.copy(busy = false, open = false, message = message)) }
                    reload()
                }
                is RecallResult.Refused -> fail(HeldProblem.Refused(result.message))
                is RecallResult.ItemsGone -> fail(HeldProblem.ItemsGone(result.names))
                RecallResult.NeedsConnection -> fail(HeldProblem.NeedsConnection)
                RecallResult.NotSaved -> fail(HeldProblem.CannotSave)
            }
        }
    }

    fun onDelete(sale: String) {
        if (state.value.busy || state.value.sales.none { it.sale == sale }) return
        mutable.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            when (val result = desk.delete(sale, newIntentKey())) {
                is SaveResult.Saved -> {
                    gone += sale
                    mutable.update { publish(it.copy(busy = false, message = HeldMessage.Deleted(sale))) }
                }
                is SaveResult.Refused -> fail(HeldProblem.Refused(result.message))
                SaveResult.NeedsConnection -> fail(HeldProblem.NeedsConnection)
                SaveResult.Rejected, SaveResult.Failed -> fail(HeldProblem.CannotSave)
            }
        }
    }

    private fun fail(problem: HeldProblem) = mutable.update { it.copy(busy = false, problem = problem) }

    /** The list as the rows read now: without deleted sales and the open sale, with each summary known so far. */
    private fun publish(state: HeldSalesState): HeldSalesState {
        val open = target.openSale()
        val sales =
            loaded
                .mapNotNull { row ->
                    val name = row.textOrNull("name")
                    if (name == null || name in gone || name == open) null else rows.sale(row, summary(name))
                }
        return state.copy(sales = sales)
    }

    private fun summary(sale: String): String? =
        lines[sale]?.joinToString(", ") { "${it.quantity} × ${target.itemName(it.itemKey) ?: it.itemKey}" }
}
