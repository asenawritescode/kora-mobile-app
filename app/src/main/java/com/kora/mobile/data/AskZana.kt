package com.kora.mobile.data

import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import org.json.JSONArray
import org.json.JSONObject

private const val CHAT_PATH = "/api/v1/ai/chat"
private const val APPROVALS_PATH = "/api/v1/ai/approvals"
private const val CHAT_READ_TIMEOUT_MS = 120_000
private val REFUSED = setOf(403, 404, 501)
private val ENGINE_JSON = Regex("""\{"error":.*\}""")

/** The page or record Ask Zana is opened from. The Engine keeps one transcript per signed-in user and context. */
data class AskContext(
    val pathname: String,
    val doctype: String? = null,
    val documentName: String? = null,
)

/** One turn of the transcript: what the person typed, or what Zana answered. */
data class AskMessage(
    val fromUser: Boolean,
    val text: String,
)

/** Zana's answer to a turn; [action] is what it did, as the Engine words it. */
data class AskReply(
    val text: String,
    val action: String?,
)

/** A tool call waiting for the person's OK. The Engine sends no plan, only the tool and when the wait ends. */
data class AskApproval(
    val id: String,
    val tool: String,
    val expiresAt: String?,
)

/** What Ask Zana reads and writes on the Engine. */
interface AskZanaSource {
    /** False only when the Engine says this person has no chat (refused or absent); unknown counts as true. */
    suspend fun available(scope: Scope): Boolean

    suspend fun transcript(
        scope: Scope,
        context: AskContext,
    ): List<AskMessage>

    suspend fun send(
        scope: Scope,
        text: String,
        context: AskContext,
    ): AskReply

    suspend fun approvals(scope: Scope): List<AskApproval>

    suspend fun approve(
        scope: Scope,
        id: String,
    )
}

/** The Engine calls Ask Zana makes; the HTTP client fits through [EngineAskZanaSource.invoke]. */
interface AskZanaTransport {
    suspend fun get(
        scope: Scope,
        path: String,
        query: Map<String, String>,
    ): Any

    suspend fun post(
        scope: Scope,
        path: String,
        body: JSONObject,
        readTimeoutMs: Int?,
    ): Any
}

/** [AskZanaSource] over the Engine's `/api/v1/ai` endpoints, the same ones Studio uses. */
class EngineAskZanaSource(
    private val transport: AskZanaTransport,
) : AskZanaSource {
    constructor(http: KoraHttpClient) : this(
        object : AskZanaTransport {
            override suspend fun get(
                scope: Scope,
                path: String,
                query: Map<String, String>,
            ) = http.get(scope, path, query)

            override suspend fun post(
                scope: Scope,
                path: String,
                body: JSONObject,
                readTimeoutMs: Int?,
            ) = http.post(scope, path, body, readTimeoutMs = readTimeoutMs)
        },
    )

    override suspend fun available(scope: Scope): Boolean =
        try {
            transport.get(scope, CHAT_PATH, emptyMap())
            true
        } catch (error: KoraError) {
            error.status !in REFUSED
        }

    override suspend fun transcript(
        scope: Scope,
        context: AskContext,
    ): List<AskMessage> = parseTranscript(transport.get(scope, CHAT_PATH, context.query()))

    override suspend fun send(
        scope: Scope,
        text: String,
        context: AskContext,
    ): AskReply {
        val body = JSONObject().put("message", text).put("context", context.json())
        return parseReply(transport.post(scope, CHAT_PATH, body, CHAT_READ_TIMEOUT_MS))
    }

    override suspend fun approvals(scope: Scope): List<AskApproval> =
        parseApprovals(transport.get(scope, APPROVALS_PATH, mapOf("state" to "pending_approval")))

    override suspend fun approve(
        scope: Scope,
        id: String,
    ) {
        transport.post(scope, "$APPROVALS_PATH/$id/grant", JSONObject(), null)
    }
}

private fun AskContext.query(): Map<String, String> =
    buildMap {
        put("pathname", pathname)
        doctype?.let { put("doctype", it) }
        documentName?.let { put("documentName", it) }
    }

private fun AskContext.json(): JSONObject =
    JSONObject().put("pathname", pathname).also { json ->
        doctype?.let { json.put("doctype", it) }
        documentName?.let { json.put("documentName", it) }
    }

/** `data.messages[]` of `GET /ai/chat`: the person's and Zana's turns, in order. Other roles are not shown. */
internal fun parseTranscript(data: Any): List<AskMessage> =
    (data as? JSONObject)?.optJSONArray("messages").objects().mapNotNull { row ->
        val text = row.optString("content")
        when (row.optString("role")) {
            "user" -> AskMessage(true, text)
            "assistant" -> AskMessage(false, text)
            else -> null
        }?.takeIf { text.isNotBlank() }
    }

/** `data` of `POST /ai/chat`. */
internal fun parseReply(data: Any): AskReply {
    val root = data as? JSONObject
    return AskReply(
        text = root?.optString("reply").orEmpty(),
        action = root?.optString("action")?.takeIf(String::isNotBlank),
    )
}

/** `data[]` of `GET /ai/approvals`; the Engine sends the zero time for "no expiry". */
internal fun parseApprovals(data: Any): List<AskApproval> =
    (data as? JSONArray).objects().map { row ->
        AskApproval(
            id = row.optString("id"),
            tool = row.optString("tool_name"),
            expiresAt = row.optString("expires_at").takeIf { it.isNotBlank() && !it.startsWith("0001") },
        )
    }

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull(::optJSONObject)

/** Why a turn failed, in the words of the Engine. */
enum class AskProblemKind { Offline, AiOff, BudgetUsedUp, Provider }

/** A failed turn: what kind it is and the Engine's own [message]. */
data class AskProblem(
    val kind: AskProblemKind,
    val message: String,
)

/**
 * Sorts a failure and unwraps the Engine's words. A provider failure arrives as text with the provider's JSON inside
 * (`... returned 503: {"error":{"code":"ai.provider_not_configured","message":"..."}}`); the inner message is the
 * one to show.
 */
internal fun askProblemOf(error: KoraError): AskProblem {
    if (error.code == "network_error") return AskProblem(AskProblemKind.Offline, error.message)
    val inner = ENGINE_JSON.find(error.message)?.value?.let { runCatching { JSONObject(it) }.getOrNull() }
    val body = inner?.optJSONObject("error")
    val code = body?.optString("code").orEmpty().ifBlank { error.code }
    val message = body?.optString("message").orEmpty().ifBlank { error.message }
    val kind =
        when {
            code == "ai.provider_not_configured" -> AskProblemKind.AiOff
            message.contains("budget", ignoreCase = true) -> AskProblemKind.BudgetUsedUp
            else -> AskProblemKind.Provider
        }
    return AskProblem(kind, message)
}
