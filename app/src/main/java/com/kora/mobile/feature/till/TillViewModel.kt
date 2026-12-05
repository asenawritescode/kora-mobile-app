package com.kora.mobile.feature.till

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.NumberSupply
import com.kora.mobile.data.SaleNumber
import com.kora.mobile.data.newIntentKey
import com.kora.mobile.data.offline.IntentDisplay
import com.kora.mobile.data.textOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.till.Cart
import com.kora.mobile.domain.till.CashBalance
import com.kora.mobile.domain.till.DraftLine
import com.kora.mobile.domain.till.HeldStamp
import com.kora.mobile.domain.till.OperationRef
import com.kora.mobile.domain.till.QuantityQuery
import com.kora.mobile.domain.till.SaleDraft
import com.kora.mobile.domain.till.SaleInputs
import com.kora.mobile.domain.till.cashBalance
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The parts of the contract the till needs besides the desk: what to send and how to read rows. */
@Suppress("LongParameterList")
class TillParts(
    val currency: Currency,
    val session: JSONObject,
    val inputs: SaleInputs,
    val recordSale: OperationRef?,
    val holdSale: OperationRef?,
    val bindings: Map<String, String>,
    /** The session row field that names the location, for stock counts; null when the page maps none. */
    val locationField: String?,
    /** The signed-in cashier's name, recorded on a held sale; null leaves it to the Engine. */
    val cashier: String? = null,
    /** The name given to the open sale when a recall holds it, with `%s` for the time. */
    val swapName: String = "Swapped at %s",
)

/**
 * The till screen: finder, open sale, cash payment. A sale keeps one intent key from the first "Take cash" until it
 * is saved, so a retry never saves it twice. Sales are saved on the device first (`queue`) and then sent (`sync`),
 * so they also work offline. The chip chosen in the finder is kept in [saved], so it survives the process dying.
 */
@Suppress("TooManyFunctions")
class TillViewModel(
    private val desk: TillDesk,
    private val numbers: SaleNumbers,
    private val parts: TillParts,
    private val clock: Clock = Clock.systemUTC(),
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val saved: SavedStateHandle = SavedStateHandle(),
) : ViewModel(),
    SaleRecall {
    private val currency = parts.currency
    private val rows = ItemRows(parts.bindings, parts.inputs.keyField, currency)
    private var items: List<CatalogItem> = emptyList()
    private var categories: List<FinderCategory> = emptyList()
    private var stock: Map<String, Int> = emptyMap()
    private var recent: List<String> = emptyList()
    private var cart = Cart()
    private var number: SaleNumber? = null
    private var supply: NumberSupply? = null
    private var saleKey: String? = null
    private var shown = SHOWN_STEP
    private var selected = FinderFilter.fromKey(saved.get<String>(FILTER_KEY))
    private var loaded = false

    private val mutable =
        MutableStateFlow(refresh(TillUiState(currency, finder = FinderState(currency), sale = sheet())))
    val state: StateFlow<TillUiState> = mutable.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            numbers.refill()
            numbers.supply().collect { onSupply(it) }
        }
    }

    /**
     * Shows the saved catalogue at once when there is one (the connection chip stays as it was), then reads the Engine
     * and replaces it. A refresh that cannot be read at all is a failure even after the saved copy was shown.
     */
    fun load() {
        viewModelScope.launch {
            desk.savedCatalogue()?.let { apply(it, connection = null) }
            val catalogue = desk.catalogue()
            if (catalogue == null) {
                mutable.update { it.copy(loading = false, loadFailed = true) }
                return@launch
            }
            apply(catalogue, connection(!catalogue.fromCache))
        }
    }

    private fun apply(
        catalogue: Catalogue,
        connection: TillConnection?,
    ) {
        items = catalogue.items.mapNotNull(rows::item)
        val location = parts.locationField?.let { parts.session.textOrNull(it) }
        stock = rows.stock(catalogue.stock, location)
        categories = rows.categories(catalogue.categories, items)
        loaded = true
        mutable.update {
            val shown = it.copy(loading = false, loadFailed = false)
            refresh(if (connection == null) shown else shown.copy(connection = connection))
        }
    }

    private suspend fun onSupply(next: NumberSupply) {
        supply = next
        if (next is NumberSupply.Low || next is NumberSupply.Exhausted) numbers.refill()
        if (number is SaleNumber.OutOfNumbers && next !is NumberSupply.Exhausted && !cart.lines.isEmpty()) {
            number = numbers.ensureCurrent()
        }
        mutable.update { refresh(it) }
    }

    fun onQueryChange(text: String) {
        shown = SHOWN_STEP
        mutable.update { refresh(it.copy(finder = it.finder.copy(query = text))) }
    }

    fun onFilterChange(filter: FinderFilter) {
        selected = filter
        saved[FILTER_KEY] = filter.key
        shown = SHOWN_STEP
        mutable.update { refresh(it) }
    }

    fun onShowMore() {
        shown += SHOWN_STEP
        mutable.update { refresh(it) }
    }

    fun onToggleInStock() =
        mutable.update { refresh(it.copy(finder = it.finder.copy(inStockOnly = !it.finder.inStockOnly))) }

    fun onUseSuggestion(text: String) = onQueryChange(text)

    /** Adds [quantity] of [item]. The first line of a sale takes the sale's number. */
    fun onAdd(
        item: FinderItem,
        quantity: Int = 1,
    ) {
        val found = items.firstOrNull { it.key == item.key } ?: return
        if (state.value.step != SaleStep.Items || quantity < 1) return
        viewModelScope.launch {
            val first = cart.lines.isEmpty()
            cartEdited()
            cart = cart.add(found.key, found.price, quantity)
            recent = (listOf(found.key) + recent.filter { it != found.key }).take(RECENT_LIMIT)
            if (first || number !is SaleNumber.Assigned) number = numbers.ensureCurrent()
            mutable.update { refresh(it.copy(finder = it.finder.copy(query = ""), problem = null)) }
        }
    }

    fun onSetQuantity(
        itemKey: String,
        quantity: Int,
    ) {
        if (quantity < 1) return onRemove(itemKey)
        cartEdited()
        cart = cart.setQuantity(itemKey, quantity)
        mutable.update { refresh(it.copy(problem = null)) }
    }

    fun onRemove(itemKey: String) {
        cartEdited()
        cart = cart.remove(itemKey)
        if (cart.lines.isEmpty()) {
            number = null
            viewModelScope.launch { numbers.clear() }
            mutable.update { refresh(it.copy(step = SaleStep.Items, cashGiven = "", problem = null)) }
        } else {
            mutable.update { refresh(it.copy(problem = null)) }
        }
    }

    fun onReview() {
        mutable.update { if (it.step == SaleStep.Items) it.copy(step = SaleStep.Review) else it }
        refreshStock()
    }

    /**
     * Reads the Engine's stock again for the items in the sale, so a saved figure that went out of date cannot block
     * a sale. Does nothing when the Engine cannot be reached. A sale on the Pay step that turns out to be short goes
     * back to the review, where the reason is shown beside the button.
     */
    private fun refreshStock() {
        if (cart.lines.isEmpty()) return
        viewModelScope.launch {
            val fetched = desk.stock() ?: return@launch
            val location = parts.locationField?.let { parts.session.textOrNull(it) }
            val fresh = rows.stock(fetched, location)
            val inSale = cart.lines.map { it.itemKey }.toSet()
            stock = stock + fresh.filterKeys { it in inSale }
            mutable.update {
                val next = refresh(it)
                if (next.step == SaleStep.Pay && !next.sale.canTakePayment) next.copy(step = SaleStep.Review) else next
            }
        }
    }

    fun onCloseSheet() =
        mutable.update {
            when (it.step) {
                SaleStep.Pay -> it.copy(step = SaleStep.Review, problem = null)
                SaleStep.Review -> it.copy(step = SaleStep.Items)
                else -> it
            }
        }

    fun onTakePayment() {
        if (!state.value.sale.canTakePayment) return
        mutable.update { it.copy(step = SaleStep.Pay, cashGiven = "", problem = null) }
        refreshStock()
    }

    fun onCashGiven(text: String) = mutable.update { it.copy(cashGiven = text, problem = null) }

    /** Saves the sale as a cash sale when the cash covers the total. Ignored while a save is running. */
    fun onTakeCash() {
        Log.i(LOG_TAG, "take cash tapped")
        val current = state.value
        when (val plan = cashPlan(current)) {
            is CashPlan.Stop -> {
                Log.i(LOG_TAG, "take cash stopped: ${plan.guard}")
                if (plan.guard == GUARD_STOCK) mutable.update { it.copy(step = SaleStep.Review) }
            }
            is CashPlan.Go -> saveCashSale(current, plan)
        }
    }

    /** Why a tap on Take cash cannot save now, or what to save. */
    private fun cashPlan(current: TillUiState): CashPlan {
        val sale = (number as? SaleNumber.Assigned)?.sale
        val operation = parts.recordSale
        val balance = currency.cashAmount(current.cashGiven)?.let { cashBalance(current.sale.total, it) }
        val guard = saleGuard(current) ?: cashGuard(sale, operation, balance)
        val change = balance as? CashBalance.Change
        val go = if (sale != null && operation != null && change != null) CashPlan.Go(sale, operation, change) else null
        return if (guard == null && go != null) go else CashPlan.Stop(guard ?: "unknown")
    }

    /** The guard that stops a cash sale for the state of the screen, or null. */
    private fun saleGuard(current: TillUiState): String? =
        when {
            current.step != SaleStep.Pay -> "not on the pay step"
            current.busy -> "a save is already running"
            current.sale.lines.any { it.shortStock != null } -> GUARD_STOCK
            !current.sale.canTakePayment -> "payment not allowed (no lines or no sale number)"
            else -> null
        }

    /** The guard that stops a cash sale for what is missing to record it, or null. */
    private fun cashGuard(
        sale: String?,
        operation: OperationRef?,
        balance: CashBalance?,
    ): String? =
        when {
            sale == null -> "no sale number"
            operation == null -> "record-sale operation not published"
            balance !is CashBalance.Change -> "cash does not cover the total"
            else -> null
        }

    private fun saveCashSale(
        current: TillUiState,
        plan: CashPlan.Go,
    ) {
        val key = saleKey ?: newIntentKey().also { saleKey = it }
        val input = parts.inputs.sale(plan.operation, draft(plan.sale), parts.session)
        mutable.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            // The save and its bookkeeping finish even if the till is torn down meanwhile: money was taken.
            withContext(NonCancellable) {
                val display = IntentDisplay(plan.sale, current.sale.total.minor, currency.code)
                when (val result = desk.save(SaleWrite.Sale, input, key, display).also { logSaved(it) }) {
                    is SaveResult.Saved -> paid(plan.sale, current.sale.total, plan.balance.amount, result.sent)
                    else -> unsaved(result)
                }
            }
        }
    }

    private fun refusalProblem(text: String) =
        if (text.isBlank()) SaleProblem.NotAccepted else SaleProblem.Refused(text)

    private fun logSaved(result: SaveResult) = Log.i(LOG_TAG, "save result: ${result.outcome()}")

    /**
     * A sale the Engine refused is kept under its key, and the same key would bring the same refusal back for any
     * change. So an edit of the cart after a refusal starts a new key; the refused write changed nothing.
     */
    private fun cartEdited() {
        if (state.value.problem is SaleProblem.Refused) saleKey = null
    }

    /** Keeps the sale and says why it was not saved: the Engine's own refusal, or a problem the cashier can retry. */
    private fun unsaved(result: SaveResult) =
        mutable.update {
            when (result) {
                is SaveResult.Refused ->
                    it.copy(busy = false, problem = refusalProblem(result.message))
                SaveResult.NeedsConnection -> it.copy(busy = false, problem = SaleProblem.NeedsConnection)
                SaveResult.Rejected -> it.copy(busy = false, problem = SaleProblem.NotAccepted)
                else -> it.copy(busy = false, problem = SaleProblem.CannotSave)
            }
        }

    private suspend fun paid(
        sale: String,
        total: Money,
        change: Money,
        sent: Boolean,
    ) {
        stock = stock.mapValues { (key, left) -> left - (cart.lines.firstOrNull { it.itemKey == key }?.quantity ?: 0) }
        saleKey = null
        cart = Cart()
        endSale()
        mutable.update {
            refresh(
                it.copy(
                    busy = false,
                    step = SaleStep.Done,
                    paid = PaidSale(sale, total, change),
                    connection = connection(sent),
                ),
            )
        }
    }

    /** Puts the open sale on hold: saved under its own key, then the till is free for the next sale. */
    fun onHold() {
        val current = state.value
        if (parts.holdSale == null || number !is SaleNumber.Assigned) return
        if (current.busy || !current.sale.canHold) return
        mutable.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            when (val result = holdOpenSale(name = null).also { logSaved(it) }) {
                is SaveResult.Saved -> {
                    cart = Cart()
                    endSale()
                    mutable.update {
                        refresh(
                            it.copy(
                                busy = false,
                                step = SaleStep.Items,
                                cashGiven = "",
                                message = TillMessage.Held,
                                connection = connection(result.sent),
                            ),
                        )
                    }
                }
                else -> unsaved(result)
            }
        }
    }

    /** Saves the open sale as a held sale under its own number; [name] is what it is called, or null for its time. */
    private suspend fun holdOpenSale(name: String?): SaveResult {
        val operation = parts.holdSale ?: return SaveResult.Rejected
        val sale = (number as? SaleNumber.Assigned)?.sale ?: return SaveResult.Rejected
        val stamp = HeldStamp(Instant.now(clock).toString(), name, parts.cashier)
        val input = parts.inputs.hold(operation, draft(sale), parts.session, stamp)
        return desk.save(SaleWrite.Hold, input, newIntentKey())
    }

    override fun openSale(): String? = (number as? SaleNumber.Assigned)?.sale

    override fun itemName(key: String): String? = items.firstOrNull { it.key == key }?.name

    override suspend fun recall(
        sale: HeldSale,
        lines: List<HeldLine>,
    ): RecallResult {
        val resolved = lines.map { it to items.firstOrNull { item -> item.key == it.itemKey } }
        val missing = resolved.filter { it.second == null }.map { it.first.itemKey }
        if (missing.isNotEmpty()) return RecallResult.ItemsGone(missing)
        val swapped = if (cart.lines.isEmpty()) null else openSale()
        if (swapped != null) holdBeforeRecall()?.let { return it }
        cart =
            resolved.fold(Cart()) { next, (line, item) ->
                if (item == null) next else next.add(item.key, item.price, line.quantity)
            }
        number = SaleNumber.Assigned(sale.sale)
        saleKey = null
        val short =
            resolved.mapNotNull { (line, item) ->
                item?.takeIf { (stock[it.key] ?: line.quantity) < line.quantity }
            }
        mutable.update {
            refresh(it.copy(step = SaleStep.Items, cashGiven = "", paid = null, problem = null))
        }
        return RecallResult.Recalled(swapped, short.map { it.name })
    }

    /** Holds the open sale so a recall loses nothing; null when it is held, else why the recall cannot go on. */
    private suspend fun holdBeforeRecall(): RecallResult? {
        val time = SWAP_TIME.format(Instant.now(clock).atZone(zone))
        return when (val held = holdOpenSale(name = parts.swapName.format(time))) {
            is SaveResult.Saved -> {
                endSaleCart()
                null
            }
            is SaveResult.Refused -> RecallResult.Refused(held.message)
            SaveResult.NeedsConnection -> RecallResult.NeedsConnection
            else -> RecallResult.NotSaved
        }
    }

    private suspend fun endSaleCart() {
        cart = Cart()
        endSale()
    }

    fun onNewSale() {
        mutable.update { refresh(it.copy(step = SaleStep.Items, cashGiven = "", paid = null, problem = null)) }
    }

    fun onMessageShown() = mutable.update { it.copy(message = null) }

    private suspend fun endSale() {
        number = null
        numbers.clear()
    }

    private fun connection(online: Boolean) = if (online) TillConnection.Online else TillConnection.Offline

    private fun draft(sale: String) =
        SaleDraft(
            lines =
                cart.lines.mapNotNull { line ->
                    items.firstOrNull { it.key == line.itemKey }?.let { DraftLine(it.row, line.quantity) }
                },
            total = cart.total,
            number = sale,
            currency = currency.takeIf { it.code.isNotEmpty() },
        )

    private fun sheet() =
        SaleSheetState(
            lines =
                cart.lines.map { line ->
                    val name = items.firstOrNull { it.key == line.itemKey }?.name.orEmpty()
                    SaleLineView(line, name, stock[line.itemKey])
                },
            currency = currency,
            number = number,
            supply = supply,
            holdOffered = parts.holdSale != null,
        )

    private fun inSale(key: String) = cart.lines.firstOrNull { it.itemKey == key }?.quantity ?: 0

    /**
     * The chip the grid obeys: the chosen one, or All when the catalogue no longer offers it (the shop has no
     * favourites, nothing is recent, the category is gone). Until the catalogue is read the choice is kept as is.
     */
    private fun effective(
        favourites: List<CatalogItem>,
        recent: List<CatalogItem>,
    ): FinderFilter {
        val choice = selected
        val offered =
            when (choice) {
                FinderFilter.All -> true
                FinderFilter.Favourites -> favourites.isNotEmpty()
                FinderFilter.Recent -> recent.isNotEmpty()
                is FinderFilter.Category -> categories.any { it.id == choice.id }
            }
        return if (!loaded || offered) choice else FinderFilter.All
    }

    /** Recomputes everything derived from the catalogue, the sale and the numbers. */
    private fun refresh(state: TillUiState): TillUiState {
        val finder = state.finder

        fun card(item: CatalogItem) = item.toFinder(stock, inSale(item.key))

        val favourites = items.filter { it.favourite != null }.sortedBy { it.favourite }
        val recents = recent.mapNotNull { key -> items.firstOrNull { it.key == key } }
        val filter = effective(favourites, recents)
        val shelf =
            when (filter) {
                FinderFilter.All -> items
                FinderFilter.Favourites -> favourites
                FinderFilter.Recent -> recents
                is FinderFilter.Category -> items.filter { it.category == filter.id }
            }
        val visible = if (finder.inStockOnly) shelf.filter { (stock[it.key] ?: 1) > 0 } else shelf
        val typed = QuantityQuery.parse(finder.query)
        val matched = visible.filter { it.matches(typed.query) }
        val byCode = matched.size == 1 && matched.first().hasCode(typed.query)
        return state.copy(
            finder =
                finder.copy(
                    filter = filter,
                    shelf = shelf.map(::card),
                    favourites = favourites.map(::card),
                    recent = recents.map(::card),
                    categories = categories,
                    results =
                        FinderResults(
                            items = matched.take(shown).map(::card),
                            total = matched.size,
                            byCode = byCode,
                            highlight = typed.query.split(' ').filter { it.isNotBlank() },
                        ),
                    scanAvailable = false,
                ),
            sale = sheet(),
            holdOffered = parts.holdSale != null,
        )
    }

    /** What a tap on Take cash does: save [sale], or stop at the named [guard]. */
    private sealed interface CashPlan {
        class Go(
            val sale: String,
            val operation: OperationRef,
            val balance: CashBalance.Change,
        ) : CashPlan

        class Stop(
            val guard: String,
        ) : CashPlan
    }

    private companion object {
        const val LOG_TAG = "ZanaTill"
        const val GUARD_STOCK = "stock short on a line"
        const val SHOWN_STEP = 20
        const val RECENT_LIMIT = 12
        const val FILTER_KEY = "finder-filter"
        val SWAP_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

/** The cash typed in a money field as [Money], or null when it is empty or not a number. */
internal fun Currency.cashAmount(text: String): Money? = minorUnits(text)
