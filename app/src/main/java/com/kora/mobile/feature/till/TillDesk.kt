package com.kora.mobile.feature.till

import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.data.ExecuteResult
import com.kora.mobile.data.NumberReserver
import com.kora.mobile.data.NumberSupply
import com.kora.mobile.data.QueueResult
import com.kora.mobile.data.RefillResult
import com.kora.mobile.data.RowsLoad
import com.kora.mobile.data.SaleNumber
import com.kora.mobile.data.SaleNumberStore
import com.kora.mobile.data.TillRepository
import com.kora.mobile.data.offline.IntentDisplay
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.OperationRef
import com.kora.mobile.domain.till.SaleInputs
import com.kora.mobile.domain.till.TillContract
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

/** The workspace currency, or null when it is not known: the till then shows plain numbers. */
fun interface CurrencySource {
    suspend fun currency(scope: Scope): Currency?
}

/** What the till shows money in: the workspace currency, else plain numbers. */
suspend fun CurrencySource.formatting(scope: Scope): Currency = currency(scope) ?: Currency.PLAIN

/** The item, category and stock rows the finder shows. [fromCache] is true when the Engine could not be reached. */
data class Catalogue(
    val items: List<JSONObject>,
    val categories: List<JSONObject>,
    val stock: List<JSONObject>,
    val fromCache: Boolean,
)

enum class SaleWrite { Sale, Hold, DeleteHeld }

sealed interface SaveResult {
    /** The write is saved on the device; [sent] is true when the Engine has it too. */
    data class Saved(
        val sent: Boolean,
    ) : SaveResult

    /** The operation is not published to this user, or the input does not fit its form. */
    data object Rejected : SaveResult

    /**
     * The Engine refused the write; [message] is its own text (empty when it gave none) and [code] its error code
     * when it gave one. Nothing was changed.
     */
    data class Refused(
        val message: String,
        val code: String? = null,
    ) : SaveResult

    /** The operation cannot be saved for later and the Engine could not be reached. */
    data object NeedsConnection : SaveResult

    /** The device could not save it; the same key is safe to try again. */
    data object Failed : SaveResult
}

/** One log line for how a save ended: its kind, the Engine's error code when it gave one, and no amounts or text. */
internal fun SaveResult.outcome(): String =
    when (this) {
        is SaveResult.Saved -> "saved sent=$sent"
        is SaveResult.Refused -> if (code.isNullOrBlank()) "refused" else "refused code=$code"
        SaveResult.Rejected -> "rejected"
        SaveResult.NeedsConnection -> "needs connection"
        SaveResult.Failed -> "failed"
    }

/** The held sales of this till as the Engine lists them; [fromCache] is true when the saved copy answered. */
data class HeldLoad(
    val rows: List<JSONObject>,
    val fromCache: Boolean,
)

/** What the held list reads and writes. */
interface HeldDesk {
    /** The held sales of the open till session, or null when they cannot be read at all. */
    suspend fun held(): HeldLoad?

    /** The line rows of the held [sale], or null when they cannot be read. */
    suspend fun lines(sale: String): List<JSONObject>?

    /** Voids the held [sale] under [key]. */
    suspend fun delete(
        sale: String,
        key: String,
    ): SaveResult
}

/** What the till screen reads and writes. */
interface TillDesk {
    /** The catalogue, or null when no item list can be read at all. */
    suspend fun catalogue(): Catalogue?

    /** The catalogue saved by the last [catalogue], read without the Engine; null when none was saved. */
    suspend fun savedCatalogue(): Catalogue? = null

    /** The stock rows as the Engine answers now; null when it cannot be reached (a saved copy does not count). */
    suspend fun stock(): List<JSONObject>? = null

    /**
     * Saves [input] under [key] (once per key) and sends what is waiting. [display] is what the waiting list shows
     * for a sale: its number and total.
     */
    suspend fun save(
        kind: SaleWrite,
        input: JSONObject,
        key: String,
        display: IntentDisplay? = null,
    ): SaveResult
}

/** Sale numbers of the open till. */
interface SaleNumbers {
    fun supply(): Flow<NumberSupply>

    suspend fun ensureCurrent(): SaleNumber

    suspend fun clear()

    suspend fun refill(): RefillResult?
}

/**
 * [TillDesk] and [HeldDesk] over the repository: reads the published queries; saves a write with `queue` then `sync`
 * when the Engine marks its operation offline-eligible, and runs it online with `execute` when it does not.
 */
@Suppress("TooManyFunctions")
class RepositoryTillDesk(
    private val repository: TillRepository,
    private val scope: Scope,
    private val catalog: EngineApplicationCatalog,
    private val contract: TillContract,
    private val session: JSONObject = JSONObject(),
    private val inputs: SaleInputs? = null,
) : TillDesk,
    HeldDesk {
    /** Items, categories and stock are independent reads, so they run side by side. */
    override suspend fun catalogue(): Catalogue? =
        coroutineScope {
            val items = async { repository.load(scope, catalog, contract.items) }
            val categories = contract.categories?.let { async { repository.load(scope, catalog, it) } }
            val stock = contract.stock?.let { async { repository.load(scope, catalog, it) } }
            val itemRows = items.await() as? RowsLoad.Loaded ?: return@coroutineScope null
            val categoryRows = categories?.await() as? RowsLoad.Loaded
            val stockRows = stock?.await() as? RowsLoad.Loaded
            val cached = itemRows.fromCache || categoryRows?.fromCache == true || stockRows?.fromCache == true
            Catalogue(itemRows.rows, categoryRows?.rows.orEmpty(), stockRows?.rows.orEmpty(), cached)
        }

    override suspend fun savedCatalogue(): Catalogue? {
        val items = repository.savedRows(scope, contract.items) ?: return null
        val categories = contract.categories?.let { repository.savedRows(scope, it) }.orEmpty()
        val stock = contract.stock?.let { repository.savedRows(scope, it) }.orEmpty()
        return Catalogue(items, categories, stock, fromCache = true)
    }

    override suspend fun stock(): List<JSONObject>? {
        val query = contract.stock ?: return null
        return (repository.load(scope, catalog, query) as? RowsLoad.Loaded)?.takeUnless { it.fromCache }?.rows
    }

    override suspend fun save(
        kind: SaleWrite,
        input: JSONObject,
        key: String,
        display: IntentDisplay?,
    ): SaveResult {
        val operation = operationOf(kind) ?: return SaveResult.Rejected
        val offline = catalog.operations.firstOrNull { it.operationRef == operation.ref }?.offlineEligible == true
        if (!offline) return run(operation, input, key)
        return when (queue(operation, input, key, display)) {
            QueueResult.Rejected -> SaveResult.Rejected
            null -> SaveResult.Failed
            else -> sendWaiting(key)
        }
    }

    private fun operationOf(kind: SaleWrite): OperationRef? =
        when (kind) {
            SaleWrite.Sale -> contract.operations.recordSale
            SaleWrite.Hold -> contract.operations.holdSale
            SaleWrite.DeleteHeld -> contract.operations.deleteHeldSale
        }

    override suspend fun held(): HeldLoad? {
        val query = contract.heldSales ?: return null
        val input = inputs?.heldQuery(query, session) ?: JSONObject()
        val load = repository.load(scope, catalog, query, input) as? RowsLoad.Loaded ?: return null
        return HeldLoad(load.rows, load.fromCache)
    }

    override suspend fun lines(sale: String): List<JSONObject>? {
        val query = contract.saleItems ?: return null
        val name = query.inputs.singleOrNull() ?: return null
        val input = JSONObject().put(name, sale)
        return (repository.load(scope, catalog, query, input) as? RowsLoad.Loaded)?.rows
    }

    override suspend fun delete(
        sale: String,
        key: String,
    ): SaveResult {
        val operation = contract.operations.deleteHeldSale ?: return SaveResult.Rejected
        val input = inputs?.deleteHeld(operation, sale, session) ?: return SaveResult.Rejected
        return save(SaleWrite.DeleteHeld, input, key)
    }

    /** Runs the write online, for an operation the Engine does not allow offline. */
    private suspend fun run(
        operation: OperationRef,
        input: JSONObject,
        key: String,
    ): SaveResult =
        when (val result = repository.execute(scope, catalog, operation, input, key)) {
            is ExecuteResult.Completed -> SaveResult.Saved(sent = true)
            ExecuteResult.NotFinished -> SaveResult.Failed
            ExecuteResult.NeedsConnection -> SaveResult.NeedsConnection
            is ExecuteResult.Refused -> SaveResult.Refused(result.error.message, result.error.code)
            ExecuteResult.NotPublished -> SaveResult.Rejected
        }

    /** The queue's answer, or null when the device could not save the write. */
    private suspend fun queue(
        operation: OperationRef,
        input: JSONObject,
        key: String,
        display: IntentDisplay?,
    ): QueueResult? =
        try {
            repository.queue(scope, catalog, operation, input, key, display)
        } catch (error: CancellationException) {
            throw error
        } catch (_: KoraError) {
            null
        }

    private suspend fun sendWaiting(key: String): SaveResult {
        val sent = runCatching { repository.sync(scope, catalog).error == null }.getOrDefault(false)
        val refusal = runCatching { repository.refusal(scope, key) }.getOrNull()
        return if (refusal != null) SaveResult.Refused(refusal) else SaveResult.Saved(sent)
    }
}

/** [SaleNumbers] over the store for one till session; [reserver] is null when the Engine publishes no reservation. */
class StoreSaleNumbers(
    private val store: SaleNumberStore,
    private val scope: Scope,
    private val till: String,
    private val reserver: NumberReserver?,
) : SaleNumbers {
    override fun supply() = store.supply(scope, till)

    override suspend fun ensureCurrent() = store.ensureCurrent(scope, till)

    override suspend fun clear() = store.setCurrent(scope, null)

    override suspend fun refill(): RefillResult? = reserver?.let { store.refill(scope, till, it) }
}
