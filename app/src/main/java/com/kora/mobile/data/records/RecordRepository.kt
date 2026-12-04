package com.kora.mobile.data.records

import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.data.EngineFrameSources
import com.kora.mobile.data.WorkspaceRepository
import com.kora.mobile.domain.NavigationModel
import com.kora.mobile.domain.model.FieldFailure
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.domain.records.RecordTypeDecoder
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/** What a page route shows: a plain list of one record type, or a page the Engine composed. */
sealed interface PageKind {
    data class List(
        val type: String,
    ) : PageKind

    data class Composed(
        val layout: JSONObject,
    ) : PageKind
}

/** The outcome of one record call. Nothing here throws for an Engine or network answer. */
sealed interface RecordResult<out T> {
    data class Ok<T>(
        val value: T,
    ) : RecordResult<T>

    /** The Engine could not be reached. */
    data object Offline : RecordResult<Nothing>

    /** 401 or 403: the person may not do this (or is signed out). */
    data class Refused(
        val status: Int,
    ) : RecordResult<Nothing>

    data object NotFound : RecordResult<Nothing>

    /**
     * The Engine rejected the values (400 or 422, or a 409 that names a field). [fields] are the rows it refused;
     * `SaveFailure.from(error, type)` sorts them for the form.
     */
    data class Invalid(
        val error: KoraError,
        val fields: List<FieldFailure> = error.fields,
    ) : RecordResult<Nothing>

    /** 409 without a field: the record changed since it was loaded. */
    data object Conflict : RecordResult<Nothing>

    data class Failed(
        val error: KoraError,
    ) : RecordResult<Nothing>
}

/** An Engine answer with its `data` already unwrapped, and the list total when the transport can read it. */
data class RecordReply(
    val data: Any,
    val total: Int? = null,
)

/** The Engine's REST calls a record needs; the HTTP client fits through [KoraHttpTransport]. */
interface RecordTransport {
    suspend fun get(
        scope: Scope,
        path: String,
        query: Map<String, String> = emptyMap(),
    ): RecordReply

    suspend fun post(
        scope: Scope,
        path: String,
        body: JSONObject,
        idempotencyKey: String,
    ): RecordReply

    suspend fun put(
        scope: Scope,
        path: String,
        body: JSONObject,
        idempotencyKey: String,
    ): RecordReply
}

/** The schema of a record type, cached and offline-safe: `WorkspaceRepository.schema` fits. */
fun interface SchemaSource {
    suspend fun schema(
        scope: Scope,
        type: String,
    ): JSONObject
}

/** [RecordTransport] over [KoraHttpClient]. The client drops `meta`, so [RecordReply.total] is always null here. */
class KoraHttpTransport(
    private val http: KoraHttpClient,
) : RecordTransport {
    override suspend fun get(
        scope: Scope,
        path: String,
        query: Map<String, String>,
    ) = RecordReply(http.get(scope, path, query))

    override suspend fun post(
        scope: Scope,
        path: String,
        body: JSONObject,
        idempotencyKey: String,
    ) = RecordReply(http.post(scope, path, body, idempotencyKey))

    override suspend fun put(
        scope: Scope,
        path: String,
        body: JSONObject,
        idempotencyKey: String,
    ) = RecordReply(http.put(scope, path, body, idempotencyKey))
}

/** One record update: [version] is the loaded record's `_version`; [idempotencyKey] makes a retry safe. */
data class UpdateRequest(
    val type: String,
    val name: String,
    val body: JSONObject,
    val version: String,
    val idempotencyKey: String,
)

/** Every Engine call of the Records package except upload. Record types are named by the caller, never here. */
interface RecordRepository {
    suspend fun schema(
        scope: Scope,
        type: String,
    ): RecordResult<RecordType>

    suspend fun pageKind(
        scope: Scope,
        route: String,
    ): RecordResult<PageKind>

    suspend fun list(
        scope: Scope,
        type: String,
        query: RecordQuery = RecordQuery(),
    ): RecordResult<RecordPage>

    suspend fun get(
        scope: Scope,
        type: String,
        name: String,
    ): RecordResult<JSONObject>

    suspend fun create(
        scope: Scope,
        type: String,
        body: JSONObject,
        idempotencyKey: String,
    ): RecordResult<JSONObject>

    /** Sends the request's body without system columns, with its version as the expected one. */
    suspend fun update(
        scope: Scope,
        request: UpdateRequest,
    ): RecordResult<JSONObject>

    suspend fun searchLinks(
        scope: Scope,
        target: String,
        term: String,
    ): RecordResult<List<LinkOption>>
}

class EngineRecordRepository(
    private val transport: RecordTransport,
    private val schemas: SchemaSource,
) : RecordRepository {
    constructor(http: KoraHttpClient, workspace: WorkspaceRepository) :
        this(KoraHttpTransport(http), { scope, type -> workspace.schema(scope, type) })

    override suspend fun schema(
        scope: Scope,
        type: String,
    ) = outcome { RecordTypeDecoder.decode(schemas.schema(scope, type)) }

    /** Answers kept for a minute: the frame and the page both ask what a page is, and most pages have no manifest. */
    private val pageKinds = ConcurrentHashMap<String, Pair<Long, RecordResult<PageKind>>>()

    override suspend fun pageKind(
        scope: Scope,
        route: String,
    ): RecordResult<PageKind> {
        val key = "${scope.key}|$route"
        val now = System.nanoTime()
        pageKinds[key]?.takeIf { now - it.first < PAGE_KIND_TTL_NANOS }?.let { return it.second }
        val result = fetchPageKind(scope, route)
        // Only a settled answer is kept; a failure is asked again.
        if (result is RecordResult.Ok || result is RecordResult.NotFound) pageKinds[key] = now to result
        return result
    }

    private suspend fun fetchPageKind(
        scope: Scope,
        route: String,
    ): RecordResult<PageKind> {
        val query = mapOf("route" to NavigationModel.manifestRoute(route))
        val answer = outcome { transport.get(scope, MANIFESTS_PATH, query).data as? JSONObject }
        val listed = EngineFrameSources.resourceOf(route)?.let { RecordResult.Ok(PageKind.List(it)) }
        return when {
            answer is RecordResult.Ok && answer.value != null -> RecordResult.Ok(PageKind.Composed(answer.value))
            answer is RecordResult.Ok -> listed ?: RecordResult.NotFound
            answer is RecordResult.NotFound -> listed ?: RecordResult.NotFound
            else -> answer.withoutValue()
        }
    }

    override suspend fun list(
        scope: Scope,
        type: String,
        query: RecordQuery,
    ) = outcome {
        val reply = transport.get(scope, resourcePath(type), query.toParams())
        val rows = (reply.data as? JSONArray).objects()
        val total = reply.total ?: if (rows.isEmpty()) 0 else null
        val hasMore = total?.let { query.offset + rows.size < it } ?: (rows.size >= query.limit)
        RecordPage(rows, total, hasMore)
    }

    override suspend fun get(
        scope: Scope,
        type: String,
        name: String,
    ) = outcome { record(transport.get(scope, resourcePath(type, name))) }

    override suspend fun create(
        scope: Scope,
        type: String,
        body: JSONObject,
        idempotencyKey: String,
    ) = outcome { record(transport.post(scope, resourcePath(type), body, idempotencyKey)) }

    override suspend fun update(
        scope: Scope,
        request: UpdateRequest,
    ) = outcome {
        val payload = JSONObject()
        request.body.keys().forEach { key ->
            if (key != VERSION && key !in SYSTEM_COLUMNS) payload.put(key, request.body.get(key))
        }
        if (request.version.isNotBlank()) payload.put(VERSION, request.version)
        val path = resourcePath(request.type, request.name)
        record(transport.put(scope, path, payload, request.idempotencyKey))
    }

    override suspend fun searchLinks(
        scope: Scope,
        target: String,
        term: String,
    ): RecordResult<List<LinkOption>> {
        val type =
            when (val found = schema(scope, target)) {
                is RecordResult.Ok -> found.value
                else -> return found.withoutValue()
            }
        val titleField = type.titleField
        val fields = (listOf(NAME, titleField) + type.searchFields).distinct()
        val query = RecordQuery(search = term, limit = LINK_LIMIT, fields = fields)
        return outcome {
            (transport.get(scope, resourcePath(target), query.toParams()).data as? JSONArray).objects().map { row ->
                val name = row.optString(NAME)
                val title = row.valueOrNull(titleField)?.toString().orEmpty()
                LinkOption(name, title.ifBlank { name })
            }
        }
    }

    private fun record(reply: RecordReply): JSONObject = reply.data as? JSONObject ?: JSONObject()

    private fun JSONArray?.objects(): List<JSONObject> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull(::optJSONObject)
    }

    private companion object {
        const val MANIFESTS_PATH = "/api/v1/page-manifests"
        const val NAME = "name"
        const val VERSION = "_version"
        const val LINK_LIMIT = 10
        val SYSTEM_COLUMNS =
            setOf(
                "name",
                "owner",
                "creation",
                "modified",
                "modified_by",
                "doc_status",
                "idx",
                "parent",
                "parentfield",
                "parenttype",
            )
    }
}

private fun resourcePath(vararg segments: String): String =
    "/api/v1/resource" + segments.joinToString("") { "/" + URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

/** Runs [call] and sorts a [KoraError] into the matching [RecordResult]; cancellation passes through. */
@Suppress("TooGenericExceptionCaught")
private suspend fun <T> outcome(call: suspend () -> T): RecordResult<T> =
    try {
        RecordResult.Ok(call())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: KoraError) {
        error.toResult()
    }

private fun KoraError.toResult(): RecordResult<Nothing> =
    when {
        code == "network_error" || (retryable && status == null) -> RecordResult.Offline
        status in REFUSED_STATUSES -> RecordResult.Refused(checkNotNull(status))
        status == HTTP_NOT_FOUND -> RecordResult.NotFound
        status == HTTP_CONFLICT && field == null -> RecordResult.Conflict
        status in INVALID_STATUSES -> RecordResult.Invalid(this)
        else -> RecordResult.Failed(this)
    }

private const val HTTP_NOT_FOUND = 404
private const val PAGE_KIND_TTL_NANOS = 60_000_000_000L
private const val HTTP_CONFLICT = 409
private val REFUSED_STATUSES = setOf(401, 403)
private val INVALID_STATUSES = setOf(400, 422, HTTP_CONFLICT)

/** A failed result of any value type as the same failure of another type. */
private fun RecordResult<*>.withoutValue(): RecordResult<Nothing> =
    when (this) {
        is RecordResult.Ok -> error("an Ok result has a value")
        is RecordResult.Offline -> this
        is RecordResult.Refused -> this
        is RecordResult.NotFound -> this
        is RecordResult.Invalid -> this
        is RecordResult.Conflict -> this
        is RecordResult.Failed -> this
    }
