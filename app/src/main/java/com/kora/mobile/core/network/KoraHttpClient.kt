package com.kora.mobile.core.network

import com.kora.mobile.core.security.SessionSecretStore
import com.kora.mobile.domain.model.FieldFailure
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

data class KoraHttpResponse(val status: Int, val headers: Map<String, List<String>>, val body: Any, val scope: Scope)

internal fun requestScopeHeaders(scope: Scope): Map<String, String> = if (scope.businessScope.kind == "legal_entity") {
    mapOf("X-Kora-Legal-Entity-ID" to requireNotNull(scope.businessScope.legalEntityId))
} else emptyMap()

/** An answer before it is read as JSON, so callers sharing one request each parse their own copy. */
private class RawResponse(
    val status: Int,
    val headers: Map<String, List<String>>,
    val text: String,
)

/** One request as it goes on the wire. */
private class Call(
    val scope: Scope,
    val method: String,
    val encodedPath: String,
    val queryString: String,
    val body: JSONObject?,
    val options: CallOptions,
)

/** Extra request headers (the idempotency key, any authorization) and a read timeout other than the usual one. */
private class CallOptions(
    val headers: Map<String, String>,
    val readTimeoutMs: Int?,
)

class KoraHttpClient(vault: SessionSecretStore) {
    private val cookies = SessionCookieJar(vault)
    private val flights = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = HashMap<String, Deferred<RawResponse>>()

    suspend fun get(scope: Scope, path: String, query: Map<String, String> = emptyMap()): Any = request(scope, "GET", path, null, query)
    suspend fun post(scope: Scope, path: String, body: JSONObject? = null, idempotencyKey: String? = null, authorization: String? = null, readTimeoutMs: Int? = null): Any = request(scope, "POST", path, body, idempotencyKey = idempotencyKey, authorization = authorization, readTimeoutMs = readTimeoutMs)
    suspend fun put(scope: Scope, path: String, body: JSONObject? = null, idempotencyKey: String? = null): Any = request(scope, "PUT", path, body, idempotencyKey = idempotencyKey)
    suspend fun delete(scope: Scope, path: String): Any = request(scope, "DELETE", path)
    suspend fun getResponse(scope: Scope, path: String, query: Map<String, String> = emptyMap()): KoraHttpResponse = requestResponse(scope, "GET", path, null, query)
    suspend fun postResponse(scope: Scope, path: String, body: JSONObject? = null, idempotencyKey: String? = null): KoraHttpResponse = requestResponse(scope, "POST", path, body, idempotencyKey = idempotencyKey)
    fun clearSession(scope: Scope) = cookies.clear(scope)
    fun bindAnonymousSession(from: Scope, to: Scope) = cookies.bindAnonymousSession(from, to)

    private suspend fun request(scope: Scope, method: String, path: String, body: JSONObject? = null, query: Map<String, String> = emptyMap(), idempotencyKey: String? = null, authorization: String? = null, readTimeoutMs: Int? = null): Any = requestResponse(scope, method, path, body, query, idempotencyKey, authorization, readTimeoutMs).body

    private suspend fun requestResponse(
        scope: Scope,
        method: String,
        path: String,
        body: JSONObject? = null,
        query: Map<String, String> = emptyMap(),
        idempotencyKey: String? = null,
        authorization: String? = null,
        readTimeoutMs: Int? = null,
    ): KoraHttpResponse {
        val started = System.nanoTime()
        val encodedPath = encodedPath(scope, path)
        val queryString =
            query.entries.joinToString("&") { (name, value) ->
                "${URLEncoder.encode(name, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
            }
        val headers =
            buildMap {
                authorization?.let { put("Authorization", it) }
                idempotencyKey?.takeIf(String::isNotBlank)?.let { put("Idempotency-Key", it) }
            }
        val call = Call(scope, method, encodedPath, queryString, body, CallOptions(headers, readTimeoutMs))
        val raw =
            try {
                // Two identical reads in flight at once (a page asking twice) share one request; writes never do.
                if (method == "GET") {
                    oneFlight("${scope.key}|$encodedPath?$queryString") { exchange(call) }
                } else {
                    withContext(Dispatchers.IO) { exchange(call) }
                }
            } catch (error: IOException) {
                logFailure(method, encodedPath, error)
                throw KoraError(
                    "network_error",
                    "Could not reach ${URI(scope.origin).host}. Check your connection.",
                    retryable = true,
                )
            }
        val parsed: Any? =
            raw.text.takeIf(String::isNotBlank)?.let { runCatching { JSONTokener(it).nextValue() }.getOrNull() }
        if (raw.status !in 200..299) throw decodeError(raw.status, parsed).also { logFailure(method, encodedPath, it) }
        val took = (System.nanoTime() - started) / NANOS_PER_MS
        android.util.Log.i("ZanaHttp", "$method $encodedPath ${raw.status} ${took}ms")
        val data =
            when (parsed) {
                is JSONObject -> parsed.opt("data") ?: parsed
                is JSONArray -> parsed
                else -> parsed ?: JSONObject()
            }
        return KoraHttpResponse(raw.status, raw.headers, data, scope)
    }

    private fun encodedPath(
        scope: Scope,
        path: String,
    ): String {
        val uri = URI(scope.origin)
        val sitePath = sitePathOf(scope)
        val basePath = (uri.path.trimEnd('/') + sitePath).replace("//", "/").trimEnd('/')
        return (basePath + path).split('/').filter(String::isNotBlank).joinToString("/", prefix = "/") { segment ->
            if (segment.contains('%')) segment else URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }
    }

    /**
     * Shares one blocking [call] between every caller that asks for the same [key] while it runs. Callers get the
     * unparsed answer, so none can change what another reads. A caller that gives up does not stop the shared call.
     */
    private suspend fun oneFlight(
        key: String,
        call: () -> RawResponse,
    ): RawResponse {
        val flight =
            synchronized(inFlight) {
                inFlight.getOrPut(key) {
                    flights.async {
                        try {
                            call()
                        } finally {
                            synchronized(inFlight) { inFlight.remove(key) }
                        }
                    }
                }
            }
        return flight.await()
    }

    /** One blocking round trip. Saves the answer's cookies once; throws [IOException] when unreachable. */
    private fun exchange(call: Call): RawResponse {
        val uri = URI(call.scope.origin)
        val query = if (call.queryString.isBlank()) "" else "?${call.queryString}"
        val address = URL("${uri.scheme}://${uri.rawAuthority}${call.encodedPath}$query")
        val writes = call.method !in setOf("GET", "HEAD")
        // No Accept-Encoding of our own: the platform asks for gzip and unpacks the answer, but only when unset.
        val connection =
            (address.openConnection() as HttpURLConnection).apply {
                requestMethod = call.method
                connectTimeout = 15000
                readTimeout = call.options.readTimeoutMs ?: 25000
                setRequestProperty("Accept", "application/json")
                requestScopeHeaders(call.scope).forEach { (name, value) -> setRequestProperty(name, value) }
                call.options.headers.forEach { (name, value) -> setRequestProperty(name, value) }
                cookies.header(call.scope, call.encodedPath)?.let { setRequestProperty("Cookie", it) }
                if (writes) {
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    cookies.csrf(call.scope)?.let { setRequestProperty("X-Kora-CSRF-Token", it) }
                    doOutput = true
                }
            }
        try {
            if (writes) {
                connection.outputStream.use { it.write((call.body?.toString() ?: "{}").toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val setCookies =
                connection.headerFields.entries
                    .filter { it.key.equals("Set-Cookie", true) }
                    .flatMap { it.value.orEmpty() }
            cookies.save(call.scope, setCookies)
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = bodyText(stream)
            val headers = connection.headerFields.filterKeys { it != null }.mapKeys { it.key!! }
            return RawResponse(status, headers, text)
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Sends [file] and the text [parts] as one multipart POST with the session cookie and CSRF header, like other
     * writes, and returns the answer's `data`. [onProgress] gets the fraction of the file sent (0 to 1). Failures
     * throw [KoraError] the same way as [post]: the Engine's own message and status, or `network_error`.
     */
    suspend fun upload(
        scope: Scope,
        path: String,
        parts: Map<String, String>,
        file: UploadFile,
        onProgress: (Float) -> Unit,
    ): Any =
        withContext(Dispatchers.IO) {
            val address = engineAddress(scope, path, emptyMap())
            val body = MultipartBody(parts, file)
            val connection =
                (address.url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = UPLOAD_CONNECT_TIMEOUT_MS
                    readTimeout = UPLOAD_READ_TIMEOUT_MS
                    doOutput = true
                    setFixedLengthStreamingMode(body.length)
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Content-Type", body.contentType)
                    requestScopeHeaders(scope).forEach { (name, value) -> setRequestProperty(name, value) }
                    cookies.header(scope, address.path)?.let { setRequestProperty("Cookie", it) }
                    cookies.csrf(scope)?.let { setRequestProperty("X-Kora-CSRF-Token", it) }
                }
            try {
                connection.outputStream.use { body.writeTo(it, onProgress) }
                val status = connection.responseCode
                val setCookies =
                    connection.headerFields
                        .filterKeys { it.equals("Set-Cookie", true) }
                        .values
                        .flatten()
                cookies.save(scope, setCookies)
                val stream = if (status in UPLOAD_SUCCESS) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val parsed = runCatching { JSONTokener(raw).nextValue() }.getOrNull()
                if (status !in UPLOAD_SUCCESS) {
                    throw decodeError(status, parsed).also { logFailure("POST", address.path, it) }
                }
                (parsed as? JSONObject)?.let { it.opt("data") ?: it } ?: JSONObject()
            } catch (error: IOException) {
                logFailure("POST", address.path, error)
                val host = address.url.host
                throw KoraError("network_error", "Could not reach $host. Check your connection.", retryable = true)
            } finally {
                connection.disconnect()
            }
        }

    /**
     * Opens a long-lived server-sent event stream with this scope's session. The caller reads lines and closes the
     * reader; a refused request throws [KoraError] with the status.
     */
    suspend fun openEventStream(
        scope: Scope,
        path: String,
        query: Map<String, String> = emptyMap(),
    ): java.io.Reader =
        withContext(Dispatchers.IO) {
            val address = engineAddress(scope, path, query)
            connectEventStream(scope, address, cookies.header(scope, address.path))
        }
}

/**
 * Maps an Engine error body onto [KoraError]. Three shapes: `{"error":"text"}` (401), `{"error":{"message"}}` (404),
 * and `{"error":{"code","message","details":{"fields":[…]}}}` or `{"error":{"errors":[…]}}` (400, 409). Field rows
 * are kept whole so a form can show each message under its field.
 */
internal fun decodeError(
    status: Int,
    payload: Any?,
): KoraError {
    val error = (payload as? JSONObject)?.opt("error")
    if (error is String) return KoraError("http_$status", error, status, retryable = status >= 500 || status == 429)
    val body = error as? JSONObject
    val first = body?.optJSONArray("errors")?.optJSONObject(0) ?: body
    return KoraError(
        code = first?.optString("code").orEmpty().ifBlank { "http_$status" },
        message = first?.optString("message").orEmpty().ifBlank { "Request failed ($status)" },
        status = status,
        field = first?.optString("field").orEmpty().takeIf(String::isNotBlank),
        retryable = status >= 500 || status == 429,
        fields = failureRows(body),
    )
}

/** The `details.fields[]` rows of the envelope, from `errors[]` when the Engine sends that form. */
private fun failureRows(body: JSONObject?): List<FieldFailure> {
    if (body == null) return emptyList()
    val errors = body.optJSONArray("errors")
    val items = errors?.let { list -> (0 until list.length()).mapNotNull(list::optJSONObject) } ?: listOf(body)
    return items.flatMap { item ->
        val rows = item.optJSONObject("details")?.optJSONArray("fields") ?: return@flatMap emptyList()
        (0 until rows.length()).mapNotNull(rows::optJSONObject).map { row ->
            FieldFailure(
                doctype = row.optString("doctype").takeIf(String::isNotBlank),
                field = row.optString("field").takeIf(String::isNotBlank),
                message = row.optString("message"),
                type = row.optString("type").takeIf(String::isNotBlank),
            )
        }
    }
}

/**
 * A page asked for a manifest the Engine has none of: that 404 means "no manifest" and the caller treats it as
 * an answer, so it is not a warning.
 */
internal fun isExpectedMiss(failure: Exception): Boolean =
    failure is KoraError && failure.status == HTTP_NOT_FOUND && failure.code == NO_MANIFEST_CODE

private const val HTTP_NOT_FOUND = 404
private const val NO_MANIFEST_CODE = "page_manifest.not_found"

/** One line per failed call: method, path (no query, body, cookies or tokens), then status and Engine error code. */
private fun logFailure(
    method: String,
    path: String,
    failure: Exception,
) {
    if (isExpectedMiss(failure)) return
    val outcome =
        if (failure is KoraError) {
            "${failure.status} ${failure.code}"
        } else {
            "network ${failure.javaClass.simpleName}"
        }
    android.util.Log.w("ZanaHttp", "$method $path -> $outcome")
}

private const val NANOS_PER_MS = 1_000_000L
private const val UPLOAD_CONNECT_TIMEOUT_MS = 15_000
private const val UPLOAD_READ_TIMEOUT_MS = 60_000
private val UPLOAD_SUCCESS = 200..299

/** The whole body of an answer as text; empty when the Engine sent none. */
private fun bodyText(stream: java.io.InputStream?): String =
    stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

/** `/s/<site>` for a path-routed workspace; empty otherwise. */
private fun sitePathOf(scope: Scope): String {
    val site = scope.siteRef?.takeIf { it.isNotBlank() } ?: return ""
    return "/s/${site.trim('/')}"
}
