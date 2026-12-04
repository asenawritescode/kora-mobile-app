package com.kora.mobile.data

import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EnginePublishedOperation
import com.kora.mobile.core.database.LocalDao
import com.kora.mobile.core.database.LocalEntry
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.OperationRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Numbers per reserved block. The published reserve operation does not carry its size, so this mirrors the
 * Engine's block size. If the Engine changes it, change this too.
 */
const val BLOCK_SIZE = 50

/** Reserve another block once this few numbers are left in the till's blocks. */
const val LOW_WATER = 10

/** A reserved run of sale numbers for one till: [next] is the counter the next sale takes, [last] the final one. */
data class NumberBlock(
    val till: String,
    val prefix: String,
    val width: Int,
    val next: Long,
    val last: Long,
) {
    /** Numbers still unused in this block. */
    val remaining: Int get() = (last - next + 1).coerceAtLeast(0).toInt()

    /** The block after one number is taken, and that number written as the Engine writes it. */
    fun take(): Pair<String, NumberBlock> = "$prefix${next.toString().padStart(width, '0')}" to copy(next = next + 1)

    companion object {
        private val NAME = Regex("^(.*?)(\\d+)$")

        /** Reads the block from the first sale name the Engine returns: the trailing digits are the counter. */
        fun from(
            till: String,
            first: String,
            size: Int = BLOCK_SIZE,
        ): NumberBlock? {
            val (prefix, digits) = NAME.matchEntire(first.trim())?.destructured ?: return null
            val start = digits.toLongOrNull() ?: return null
            return NumberBlock(till, prefix, digits.length, start, start + size - 1)
        }
    }
}

/** How many numbers the till can still hand out, for the markers that warn the cashier. */
sealed interface NumberSupply {
    data class Ready(
        val remaining: Int,
    ) : NumberSupply

    /** At or under [LOW_WATER]: a refill is due, and sales go on with what is left. */
    data class Low(
        val remaining: Int,
    ) : NumberSupply

    /** Every block is spent; a new sale cannot be numbered until a refill succeeds. */
    data object Exhausted : NumberSupply
}

/** The number of the open sale, or why there is none. */
sealed interface SaleNumber {
    data class Assigned(
        val sale: String,
    ) : SaleNumber

    /** No saved number is left and the Engine could not be asked for more. */
    data object OutOfNumbers : SaleNumber
}

/** The outcome of asking the Engine for a new block. */
sealed interface RefillResult {
    data class Added(
        val remaining: Int,
    ) : RefillResult

    /** The till still has enough numbers; nothing was asked. */
    data object NotNeeded : RefillResult

    /** The Engine answered but reserved nothing. */
    data object NothingReserved : RefillResult

    /** The Engine could not be reached or refused; the same request is repeated on the next try. */
    data class Failed(
        val error: KoraError,
    ) : RefillResult
}

/** Reserves a block for the till session; returns the block's first sale name, or "" when nothing was reserved. */
fun interface NumberReserver {
    suspend fun reserve(
        tillSession: String,
        idempotencyKey: String,
    ): String
}

/** Runs the published reserve operation online, under the given key so a repeated call returns the same block. */
class OperationNumberReserver(
    private val http: KoraHttpClient,
    private val scope: Scope,
    private val operation: EnginePublishedOperation,
    private val sessionField: String,
) : NumberReserver {
    override suspend fun reserve(
        tillSession: String,
        idempotencyKey: String,
    ): String {
        val schema = JSONObject().put("id", operation.inputSchema.id).put("version", operation.inputSchema.version)
        val body =
            JSONObject()
                .put("meta", JSONObject().put("idempotency_key", idempotencyKey))
                .put("input_schema", schema)
                .put("input", JSONObject().put(sessionField, tillSession))
        val path = "/api/v2/modules/operations/${operation.operationRef}/execute"
        return reservedReference(http.postResponse(scope, path, body, idempotencyKey).body)
    }

    companion object {
        /** The reserver for [operation], or null when it is not published or does not take exactly one input. */
        fun of(
            http: KoraHttpClient,
            scope: Scope,
            catalog: EngineApplicationCatalog,
            operation: OperationRef,
        ): OperationNumberReserver? {
            val published = catalog.operations.firstOrNull { it.operationRef == operation.ref } ?: return null
            val field = operation.inputs.keys.singleOrNull() ?: return null
            return OperationNumberReserver(http, scope, published, field)
        }
    }
}

/**
 * The first sale name of a completed receipt, or "" when it carries none. A receipt that is not completed yet throws a
 * retryable [KoraError], so the same request key is asked again.
 */
internal fun reservedReference(receipt: Any): String {
    val json =
        receipt as? JSONObject
            ?: throw KoraError("invalid_receipt", "Engine returned an invalid receipt", retryable = true)
    if (json.optString("status") != "completed") {
        throw KoraError("operation_not_finished", "The numbers are not reserved yet", retryable = true)
    }
    val output = json.optJSONObject("output") ?: return ""
    val declared = if (output.has("command")) output.optJSONObject("output") ?: output else output
    return declared.textOrNull("reference").orEmpty()
}

/**
 * Sale numbers for a till that may be offline. The Engine reserves blocks of numbers; the store keeps them, and the
 * open sale's number, in the local database, so a restart never hands the same number out twice and the till keeps
 * numbering sales from the remaining block while offline.
 */
class SaleNumberStore(
    private val dao: LocalDao,
    private val cipher: PayloadCipher,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val slotLock = Mutex()
    private val refillLock = Mutex()

    /** The till's supply as it changes, from the saved blocks. */
    fun supply(
        scope: Scope,
        till: String,
    ): Flow<NumberSupply> =
        dao
            .observeEntries(scope.key, CATEGORY)
            .map { entries -> (entries.firstOrNull()?.let(::decode) ?: Slot()).blocks.supply(till) }
            .distinctUntilChanged()

    /** The open sale's number, or null when the sale has none yet. */
    suspend fun current(scope: Scope): String? = slotLock.withLock { read(scope).current }

    /** Keeps [sale] as the open sale's number (a resumed held sale), or clears it when the cart empties. */
    suspend fun setCurrent(
        scope: Scope,
        sale: String?,
    ) = slotLock.withLock { write(scope, read(scope).copy(current = sale)) }

    /** The open sale's number, taking the next one from the till's blocks when the sale has none yet. */
    suspend fun ensureCurrent(
        scope: Scope,
        till: String,
    ): SaleNumber =
        slotLock.withLock {
            val slot = read(scope)
            slot.current?.let { return@withLock SaleNumber.Assigned(it) }
            val index = slot.blocks.indexOfFirst { it.till == till && it.remaining > 0 }
            if (index < 0) return@withLock SaleNumber.OutOfNumbers
            val (sale, rest) = slot.blocks[index].take()
            val blocks = slot.blocks.mapIndexed { i, block -> if (i == index) rest else block }
            write(scope, slot.copy(blocks = blocks, current = sale))
            SaleNumber.Assigned(sale)
        }

    /**
     * Reserves another block when the till is low. The request key is saved before the call and kept until a block
     * is stored, so a retry or a restart repeats the same request and the Engine returns the same block.
     */
    suspend fun refill(
        scope: Scope,
        till: String,
        reserver: NumberReserver,
    ): RefillResult =
        refillLock.withLock {
            val key = slotLock.withLock { keyForRefill(scope, till) }
            if (key == null) {
                RefillResult.NotNeeded
            } else {
                try {
                    store(scope, till, NumberBlock.from(till, reserver.reserve(till, key)))
                } catch (error: KoraError) {
                    RefillResult.Failed(error)
                }
            }
        }

    /** Adds the reserved [block] (if any) and ends the pending refill request. */
    private suspend fun store(
        scope: Scope,
        till: String,
        block: NumberBlock?,
    ): RefillResult =
        slotLock.withLock {
            val slot = read(scope)
            val blocks = if (block == null) slot.blocks else slot.blocks + block
            write(scope, slot.copy(blocks = blocks, refillKey = null))
            if (block == null) RefillResult.NothingReserved else RefillResult.Added(blocks.remainingFor(till))
        }

    /** The saved request key for a needed refill (a fresh one is saved first), or null when none is needed. */
    private suspend fun keyForRefill(
        scope: Scope,
        till: String,
    ): String? {
        val slot = read(scope)
        if (slot.blocks.remainingFor(till) > LOW_WATER) return null
        val key = slot.refillKey ?: UUID.randomUUID().toString()
        if (slot.refillKey == null) write(scope, slot.copy(refillKey = key))
        return key
    }

    private suspend fun read(scope: Scope): Slot = dao.getEntry(scope.key, ENTRY)?.let(::decode) ?: Slot()

    private suspend fun write(
        scope: Scope,
        slot: Slot,
    ) {
        val kept = slot.copy(blocks = slot.blocks.filter { it.remaining > 0 })
        dao.putEntry(LocalEntry(scope.key, ENTRY, cipher.encrypt(kept.toJson().toString()), clock(), CATEGORY))
    }

    private fun decode(entry: LocalEntry): Slot? =
        cipher.decrypt(entry.encryptedPayload)?.let { Slot.fromJson(JSONObject(it)) }

    private companion object {
        const val CATEGORY = "sale_numbers"
        const val ENTRY = "sale-numbers-v1"
    }
}

private fun List<NumberBlock>.remainingFor(till: String): Int = filter { it.till == till }.sumOf { it.remaining }

private fun List<NumberBlock>.supply(till: String): NumberSupply =
    when (val count = remainingFor(till)) {
        0 -> NumberSupply.Exhausted
        in 1..LOW_WATER -> NumberSupply.Low(count)
        else -> NumberSupply.Ready(count)
    }

/** What is saved for one scope: the blocks, the open sale's number and the key of a refill that has not finished. */
private data class Slot(
    val blocks: List<NumberBlock> = emptyList(),
    val current: String? = null,
    val refillKey: String? = null,
) {
    fun toJson(): JSONObject =
        JSONObject()
            .put("current", current ?: JSONObject.NULL)
            .put("refill_key", refillKey ?: JSONObject.NULL)
            .put(
                "blocks",
                JSONArray(
                    blocks.map {
                        JSONObject()
                            .put("till", it.till)
                            .put("prefix", it.prefix)
                            .put("width", it.width)
                            .put("next", it.next)
                            .put("last", it.last)
                    },
                ),
            )

    companion object {
        fun fromJson(json: JSONObject): Slot {
            val array = json.optJSONArray("blocks") ?: JSONArray()
            val blocks =
                (0 until array.length()).map {
                    val block = array.getJSONObject(it)
                    NumberBlock(
                        block.getString("till"),
                        block.getString("prefix"),
                        block.getInt("width"),
                        block.getLong("next"),
                        block.getLong("last"),
                    )
                }
            return Slot(blocks, json.textOrNull("current"), json.textOrNull("refill_key"))
        }
    }
}
