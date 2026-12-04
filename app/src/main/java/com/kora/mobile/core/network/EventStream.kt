package com.kora.mobile.core.network

import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import java.io.FilterReader
import java.io.Reader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

private const val CONNECT_TIMEOUT_MS = 15_000
private const val SUCCESS_FIRST = 200
private const val SUCCESS_LAST = 299
private const val SERVER_ERROR = 500
private const val TOO_MANY_REQUESTS = 429

/** Where a request for [path] goes: the encoded path (for cookie matching) and the full address. */
internal class EngineAddress(
    val path: String,
    val url: URL,
)

/** The address of an Engine [path] for [scope]: workspace prefix `/s/<site>`, encoded segments and query. */
internal fun engineAddress(
    scope: Scope,
    path: String,
    query: Map<String, String>,
): EngineAddress {
    val uri = URI(scope.origin)
    val site = scope.siteRef?.trim('/')?.takeIf { it.isNotEmpty() }
    val sitePath = if (site == null) "" else "/s/$site"
    val basePath = (uri.path.trimEnd('/') + sitePath).replace("//", "/").trimEnd('/')
    val encoded =
        (basePath + path)
            .split('/')
            .filter(String::isNotBlank)
            .joinToString("/", prefix = "/") { segment ->
                if (segment.contains('%')) segment else URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            }
    val queryString =
        query.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
    val suffix = if (queryString.isBlank()) "" else "?$queryString"
    return EngineAddress(encoded, URL("${uri.scheme}://${uri.rawAuthority}$encoded$suffix"))
}

/**
 * Opens a server-sent event GET: the session cookie and the legal-entity header of [scope], `Accept:
 * text/event-stream` and no read timeout, because the stream stays quiet between events. A refusal throws a
 * [KoraError] with the status; closing the returned reader closes the connection.
 */
internal fun connectEventStream(
    scope: Scope,
    address: EngineAddress,
    cookie: String?,
): Reader {
    val connection =
        (address.url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = 0
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("Cache-Control", "no-cache")
            requestScopeHeaders(scope).forEach { (name, value) -> setRequestProperty(name, value) }
            cookie?.let { setRequestProperty("Cookie", it) }
        }
    var opened = false
    try {
        val status = connection.responseCode
        if (status !in SUCCESS_FIRST..SUCCESS_LAST) {
            throw KoraError(
                "http_$status",
                "Request failed ($status)",
                status,
                retryable = status >= SERVER_ERROR || status == TOO_MANY_REQUESTS,
            )
        }
        val reader =
            object : FilterReader(connection.inputStream.reader(Charsets.UTF_8)) {
                override fun close() {
                    try {
                        super.close()
                    } finally {
                        connection.disconnect()
                    }
                }
            }
        opened = true
        return reader
    } finally {
        if (!opened) connection.disconnect()
    }
}
