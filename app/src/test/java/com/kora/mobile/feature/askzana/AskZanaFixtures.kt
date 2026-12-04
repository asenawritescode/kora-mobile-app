package com.kora.mobile.feature.askzana

import com.kora.mobile.core.network.decodeError
import com.kora.mobile.data.AskZanaTransport
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import org.json.JSONObject
import org.json.JSONTokener

/**
 * The Engine's answers to Ask Zana, kept as files under test resources: captured from a real Engine or built from
 * Studio's types.
 */
internal object AskZanaFixtures {
    val scope = Scope("instance", "https://example.test", "shop", "alice")

    fun body(name: String): Any =
        JSONTokener(
            checkNotNull(AskZanaFixtures::class.java.getResource("/askzana/$name.json")) { name }.readText(),
        ).nextValue()

    /** What the HTTP client returns: the envelope's `data`. */
    fun data(name: String): Any = (body(name) as JSONObject).opt("data") ?: body(name)

    /** What the HTTP client throws for an error answer. */
    fun failure(
        name: String,
        status: Int,
    ): KoraError = decodeError(status, body(name))
}

/** Answers each Engine path from a fixture, or throws, and records every call. */
internal class FakeEngine(
    private val reads: MutableMap<String, () -> Any> = mutableMapOf(),
    private val writes: MutableMap<String, () -> Any> = mutableMapOf(),
) : AskZanaTransport {
    val calls = mutableListOf<String>()
    val queries = mutableMapOf<String, Map<String, String>>()
    var lastBody: JSONObject? = null
    var lastTimeout: Int? = null

    fun read(
        path: String,
        answer: () -> Any,
    ) = apply { reads[path] = answer }

    fun write(
        path: String,
        answer: () -> Any,
    ) = apply { writes[path] = answer }

    override suspend fun get(
        scope: Scope,
        path: String,
        query: Map<String, String>,
    ): Any {
        calls += "GET $path"
        queries[path] = query
        return (reads[path] ?: error("no fixture for GET $path"))()
    }

    override suspend fun post(
        scope: Scope,
        path: String,
        body: JSONObject,
        readTimeoutMs: Int?,
    ): Any {
        calls += "POST $path"
        lastBody = body
        lastTimeout = readTimeoutMs
        return (writes[path] ?: error("no fixture for POST $path"))()
    }
}
