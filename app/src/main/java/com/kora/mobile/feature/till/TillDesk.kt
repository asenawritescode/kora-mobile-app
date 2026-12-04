package com.kora.mobile.feature.till

import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.data.NumberReserver
import com.kora.mobile.data.NumberSupply
import com.kora.mobile.data.QueueResult
import com.kora.mobile.data.RefillResult
import com.kora.mobile.data.RowsLoad
import com.kora.mobile.data.SaleNumber
import com.kora.mobile.data.SaleNumberStore
import com.kora.mobile.data.TillRepository
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.OperationRef
import com.kora.mobile.domain.till.TillContract
import kotlinx.coroutines.CancellationException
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

enum class SaleWrite { Sale, Hold }

sealed interface SaveResult {
    /** The write is saved on the device; [sent] is true when the Engine has it too. */
    data class Saved(
        val sent: Boolean,
    ) : SaveResult

    /** The operation is not published to this user, or the input does not fit its form. */
    data object Rejected : SaveResult

    /** The device could not save it; the same key is safe to try again. */
    data object Failed : SaveResult
}

/** What the till screen reads and writes. */
interface TillDesk {
    /** The catalogue, or null when no item list can be read at all. */
    suspend fun catalogue(): Catalogue?

    /** Saves [input] under [key] (once per key) and sends what is waiting. */
    suspend fun save(
        kind: SaleWrite,
        input: JSONObject,
        key: String,
    ): SaveResult
}

/** Sale numbers of the open till. */
interface SaleNumbers {
    fun supply(): Flow<NumberSupply>

    suspend fun ensureCurrent(): SaleNumber

    suspend fun clear()

    suspend fun refill(): RefillResult?
}

/** [TillDesk] over the repository: reads the published queries, saves writes with `queue` then `sync`. */
class RepositoryTillDesk(
    private val repository: TillRepository,
    private val scope: Scope,
    private val catalog: EngineApplicationCatalog,
    private val contract: TillContract,
) : TillDesk {
    override suspend fun catalogue(): Catalogue? {
        val items = repository.load(scope, catalog, contract.items) as? RowsLoad.Loaded ?: return null
        val categories = contract.categories?.let { repository.load(scope, catalog, it) } as? RowsLoad.Loaded
        val stock = contract.stock?.let { repository.load(scope, catalog, it) } as? RowsLoad.Loaded
        val cached = items.fromCache || categories?.fromCache == true || stock?.fromCache == true
        return Catalogue(items.rows, categories?.rows.orEmpty(), stock?.rows.orEmpty(), cached)
    }

    override suspend fun save(
        kind: SaleWrite,
        input: JSONObject,
        key: String,
    ): SaveResult {
        val operation =
            (if (kind == SaleWrite.Sale) contract.operations.recordSale else contract.operations.holdSale)
                ?: return SaveResult.Rejected
        return when (queue(operation, input, key)) {
            QueueResult.Rejected -> SaveResult.Rejected
            null -> SaveResult.Failed
            else -> sendWaiting()
        }
    }

    /** The queue's answer, or null when the device could not save the write. */
    private suspend fun queue(
        operation: OperationRef,
        input: JSONObject,
        key: String,
    ): QueueResult? =
        try {
            repository.queue(scope, catalog, operation, input, key)
        } catch (error: CancellationException) {
            throw error
        } catch (_: KoraError) {
            null
        }

    private suspend fun sendWaiting(): SaveResult {
        val sent = runCatching { repository.sync(scope, catalog).error == null }.getOrDefault(false)
        return SaveResult.Saved(sent)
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
