package com.kora.mobile.data

import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.contracts.decodeQueryPage
import com.kora.mobile.core.database.LocalDao
import com.kora.mobile.core.database.OfflineIntentEntity
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.data.offline.IntentDisplay
import com.kora.mobile.data.offline.OfflineRecordRepository
import com.kora.mobile.data.offline.SyncResult
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.OperationRef
import com.kora.mobile.domain.till.QueryRef
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/** One page of rows from a published query; [nextCursor] is null on the last page. */
data class RowsPage(
    val rows: List<JSONObject>,
    val nextCursor: String?,
)

/** The rows of a whole query, or why there are none. */
sealed interface RowsLoad {
    /** [fromCache] is true when the Engine could not be reached and the saved copy answered. */
    data class Loaded(
        val rows: List<JSONObject>,
        val fromCache: Boolean,
    ) : RowsLoad

    /** The query is not in the actor's catalogue. */
    data object NotPublished : RowsLoad

    /** The Engine could not be reached and nothing is saved for this query. */
    data object Unavailable : RowsLoad

    /** The Engine answered with an error that a saved copy must not hide, such as a signed-out session. */
    data class Failed(
        val error: KoraError,
    ) : RowsLoad
}

/** The outcome of handing a write to the durable queue. */
sealed interface QueueResult {
    /** The write is saved under [key]; it is sent when the queue syncs. */
    data class Queued(
        val key: String,
        val localId: String,
    ) : QueueResult

    /** A write with this key was already saved; nothing was added. */
    data class AlreadyQueued(
        val key: String,
        val localId: String,
    ) : QueueResult

    /** The operation is not published for the actor, or the input does not fit its form. */
    data object Rejected : QueueResult
}

/** What came of running one published operation online under an intent key. Nothing here is ever queued. */
sealed interface ExecuteResult {
    /** The Engine finished the operation; [output] is the declared output (empty when it declares none). */
    data class Completed(
        val output: JSONObject,
    ) : ExecuteResult

    /** Accepted or still running, or the Engine failed to answer: repeat the call under the same key. */
    data object NotFinished : ExecuteResult

    /** The Engine could not be reached. The operation is online-only, so it is never queued: ask for a connection. */
    data object NeedsConnection : ExecuteResult

    /** The Engine refused the operation (a 4xx answer or a rejected receipt); repeating it will not help. */
    data class Refused(
        val error: KoraError,
    ) : ExecuteResult

    /** The operation is not in the actor's catalogue. */
    data object NotPublished : ExecuteResult
}

enum class QueueStatus { Waiting, Done, NeedsReview }

/** One saved write as the screens show it. */
data class QueuedWrite(
    val key: String,
    val operationRef: String,
    val status: QueueStatus,
    val display: IntentDisplay? = null,
)

/** The durable queue as a list of writes; [waiting] and [needsReview] feed the connection markers. */
data class QueueState(
    val writes: List<QueuedWrite>,
) {
    val waiting: Int get() = writes.count { it.status == QueueStatus.Waiting }
    val needsReview: Int get() = writes.count { it.status == QueueStatus.NeedsReview }
}

/** A text field of a row, or null when the Engine sent no value (older Engines omit the `*_name` fields). */
fun JSONObject.textOrNull(field: String): String? =
    if (isNull(field)) null else optString(field).takeIf(String::isNotBlank)

/** A fresh key for one intent. The screen keeps it until the intent has a receipt and reuses it on every retry. */
fun newIntentKey(): String = UUID.randomUUID().toString()

/**
 * Reads the published till queries (paged by cursor) and keeps the last full answer of each in `offline_facts`, so
 * the till opens offline. Writes go through [OfflineRecordRepository.enqueue] under the caller's intent key.
 */
@Suppress("TooManyFunctions")
class TillRepository(
    private val http: KoraHttpClient,
    private val decoder: EngineContractDecoder,
    private val dao: LocalDao,
    private val cipher: PayloadCipher,
    private val offline: OfflineRecordRepository,
) {
    private val queueLock = Mutex()

    /** One page from the query's published route; throws [KoraError] when the Engine cannot be reached. */
    suspend fun page(
        scope: Scope,
        catalog: EngineApplicationCatalog,
        query: QueryRef,
        input: JSONObject = JSONObject(),
        cursor: String? = null,
    ): RowsPage? {
        val route = publishedRoute(catalog, query) ?: return null
        val body = JSONObject().put("input", input).put("limit", query.pageLimit)
        cursor?.takeIf(String::isNotBlank)?.let { body.put("cursor", it) }
        val page = decoder.decodeQueryPage(http.postResponse(scope, route, body).body.toString())
        return RowsPage(page.data.objects(), page.nextCursor)
    }

    /**
     * Reads every page of [query] and saves the result for offline use. When the Engine cannot be reached the saved
     * copy answers; other Engine errors are returned, never hidden by old data.
     */
    suspend fun load(
        scope: Scope,
        catalog: EngineApplicationCatalog,
        query: QueryRef,
        input: JSONObject = JSONObject(),
    ): RowsLoad {
        if (publishedRoute(catalog, query) == null) return RowsLoad.NotPublished
        return try {
            val rows = mutableListOf<JSONObject>()
            var cursor: String? = null
            var pages = 0
            do {
                val next = page(scope, catalog, query, input, cursor) ?: return RowsLoad.NotPublished
                rows += next.rows
                cursor = next.nextCursor
            } while (cursor != null && ++pages < MAX_PAGES)
            save(scope, query, input, rows)
            RowsLoad.Loaded(rows, fromCache = false)
        } catch (error: CancellationException) {
            throw error
        } catch (error: KoraError) {
            if (error.retryable) {
                saved(scope, query, input)?.let { RowsLoad.Loaded(it, fromCache = true) }
                    ?: RowsLoad.Unavailable
            } else {
                RowsLoad.Failed(error)
            }
        }
    }

    /** The rows of [query] saved by the last full [load], or null when none were. Never calls the Engine. */
    suspend fun savedRows(
        scope: Scope,
        query: QueryRef,
        input: JSONObject = JSONObject(),
    ): List<JSONObject>? = saved(scope, query, input)

    /** The saved rows of [query] as they change: emits after every [load], and from the first collect while offline. */
    fun observe(
        scope: Scope,
        query: QueryRef,
        input: JSONObject = JSONObject(),
    ): Flow<List<JSONObject>> =
        dao.observeFacts(scope.key, cacheOwner(query, input)).map { facts ->
            facts.filter { !it.deleted }.mapNotNull { fact ->
                fact.encryptedData?.let(cipher::decrypt)?.let(::JSONObject)
            }
        }

    /**
     * Saves [input] as a durable write of [operation] under [key]. A key that is already saved adds nothing, so a
     * double tap or a restart that repeats the intent still produces one write. [display] is kept in plain beside the
     * encrypted input so lists can show the write without reading it.
     */
    suspend fun queue(
        scope: Scope,
        catalog: EngineApplicationCatalog,
        operation: OperationRef,
        input: JSONObject,
        key: String,
        display: IntentDisplay? = null,
    ): QueueResult =
        queueLock.withLock {
            val saved = offline.observeIntents(scope).first().firstOrNull { it.idempotencyKey == key }
            if (saved != null) return QueueResult.AlreadyQueued(key, saved.localOperationId)
            val published =
                catalog.operations.firstOrNull { it.operationRef == operation.ref } ?: return QueueResult.Rejected
            try {
                QueueResult.Queued(key, offline.enqueue(scope, catalog, published, input, key, display = display))
            } catch (_: IllegalArgumentException) {
                QueueResult.Rejected
            }
        }

    /**
     * Runs [operation] online under [key] and returns its receipt: POST `/api/v2/modules/operations/{ref}/execute` with
     * the key as `Idempotency-Key`, so a repeat with the same key returns the same receipt and never runs twice. For
     * operations that are not offline-eligible (open, close, cash in and out, number reservation): it never queues.
     */
    suspend fun execute(
        scope: Scope,
        catalog: EngineApplicationCatalog,
        operation: OperationRef,
        input: JSONObject,
        key: String,
    ): ExecuteResult {
        val published =
            catalog.operations.firstOrNull { it.operationRef == operation.ref } ?: return ExecuteResult.NotPublished
        val schema = JSONObject().put("id", published.inputSchema.id).put("version", published.inputSchema.version)
        val body =
            JSONObject()
                .put("meta", JSONObject().put("idempotency_key", key))
                .put("input_schema", schema)
                .put("input", input)
        val path = "/api/v2/modules/operations/${operation.ref}/execute"
        return try {
            receiptResult(http.postResponse(scope, path, body, key).body)
        } catch (error: CancellationException) {
            throw error
        } catch (error: KoraError) {
            when {
                error.code == NETWORK_ERROR -> ExecuteResult.NeedsConnection
                error.retryable -> ExecuteResult.NotFinished
                else -> ExecuteResult.Refused(error)
            }
        }
    }

    /**
     * The Engine's refusal of the saved write under [key], once a sync has shown it: its own text (empty when it gave
     * none), or null while the write is waiting, applied or unknown.
     */
    suspend fun refusal(
        scope: Scope,
        key: String,
    ): String? {
        val intent = offline.observeIntents(scope).first().firstOrNull { it.idempotencyKey == key } ?: return null
        return if (intent.status in REFUSED_STATUSES) intent.lastError.orEmpty() else null
    }

    /** Sends the saved writes; failures stay on the writes and show in [queueState]. */
    suspend fun sync(
        scope: Scope,
        catalog: EngineApplicationCatalog,
    ): SyncResult = offline.sync(scope, catalog)

    /** The saved writes and what became of them. */
    fun queueState(scope: Scope): Flow<QueueState> =
        offline.observeIntents(scope).map { intents ->
            QueueState(
                intents.map { QueuedWrite(it.idempotencyKey, it.operationRef, statusOf(it.status), it.display()) },
            )
        }

    private suspend fun save(
        scope: Scope,
        query: QueryRef,
        input: JSONObject,
        rows: List<JSONObject>,
    ) {
        val keyed = rows.mapIndexed { index, row -> "%08d".format(index) to (row as Any) }
        offline.replaceSnapshot(scope, cacheOwner(query, input), keyed, complete = true)
    }

    private suspend fun saved(
        scope: Scope,
        query: QueryRef,
        input: JSONObject,
    ): List<JSONObject>? {
        val facts = dao.facts(scope.key, cacheOwner(query, input))
        if (facts.isEmpty()) return null
        val rows = facts.map { fact -> fact.encryptedData?.let(cipher::decrypt)?.let(::JSONObject) }
        return rows.takeIf { null !in it }?.filterNotNull()
    }

    /** The fact owner for one query and input; prefixed so it never meets the Engine feed's facts. */
    private fun cacheOwner(
        query: QueryRef,
        input: JSONObject,
    ): String = "till/${query.ownerModuleId}/${query.name}/${digest(input.toString())}"
}

/** Reads an execute receipt: only a completed one is done; running ones are retried, rejected ones are refused. */
internal fun receiptResult(receipt: Any): ExecuteResult {
    val json = receipt as? JSONObject ?: return ExecuteResult.NotFinished
    return when (val status = json.optString("status")) {
        "completed" -> {
            val output = json.optJSONObject("output") ?: JSONObject()
            ExecuteResult.Completed(if (output.has("command")) output.optJSONObject("output") ?: output else output)
        }
        "rejected", "conflict", "failed" -> {
            val detail = json.optJSONObject("error")?.optString("message").orEmpty()
            ExecuteResult.Refused(KoraError(status, detail.ifBlank { "Operation $status" }))
        }
        else -> ExecuteResult.NotFinished
    }
}

private fun publishedRoute(
    catalog: EngineApplicationCatalog,
    query: QueryRef,
): String? = catalog.queries.firstOrNull { it.ownerModuleId == query.ownerModuleId && it.name == query.name }?.route

private fun org.json.JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

private fun OfflineIntentEntity.display(): IntentDisplay? {
    val number = displayNumber ?: return null
    return IntentDisplay(number, displayTotalMinor ?: return null, displayCurrency.orEmpty())
}

private fun statusOf(status: String) =
    when (status) {
        "applied" -> QueueStatus.Done
        "queued", "sent", "accepted", "outcome_unknown" -> QueueStatus.Waiting
        else -> QueueStatus.NeedsReview
    }

private fun digest(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).take(DIGEST_BYTES).joinToString("") {
        "%02x".format(it.toInt() and BYTE_MASK)
    }

private val REFUSED_STATUSES = setOf("rejected", "conflict", "blocked")
private const val NETWORK_ERROR = "network_error"
private const val MAX_PAGES = 200
private const val DIGEST_BYTES = 8
private const val BYTE_MASK = 0xff
