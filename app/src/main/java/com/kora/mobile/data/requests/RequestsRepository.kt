package com.kora.mobile.data.requests

import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.records.RecordTransport
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.OffsetDateTime

/** The answers the phone gives to a request: the two of an approval. The wire names are the Engine's. */
enum class Answer(
    val wire: String,
) {
    Approve("approve"),
    Reject("reject"),
}

/**
 * One request waiting for, or answered by, this person. [answerWith] holds the assignment id each [Answer] is
 * recorded against, and only the answers the Engine allows this user right now: an empty map means no buttons.
 */
data class ApprovalRequest(
    val id: String,
    val title: String,
    val message: String,
    val requester: String,
    val createdAt: Long?,
    val dueAt: Long?,
    val status: String,
    val outcome: String?,
    val revision: String,
    val answerWith: Map<Answer, String>,
) {
    /** True while the Engine still waits for this person's answer. */
    val canDecide: Boolean get() = answerWith.isNotEmpty()
}

/** One page of the inbox; [more] is true when the Engine has another page. */
data class Inbox(
    val items: List<ApprovalRequest>,
    val more: Boolean,
)

/** The Engine's request inbox (`/api/v2/requests`) as the Approvals page uses it. */
interface RequestsRepository {
    suspend fun inbox(scope: Scope): RecordResult<Inbox>

    suspend fun get(
        scope: Scope,
        id: String,
    ): RecordResult<ApprovalRequest>

    /** Records [answer] against the request's own assignment; [comment] is the optional note of a rejection. */
    suspend fun respond(
        scope: Scope,
        request: ApprovalRequest,
        answer: Answer,
        comment: String,
        idempotencyKey: String,
    ): RecordResult<Unit>
}

/** Who a person is, by the name the Engine stores: the person's full name, or null when unknown. */
fun interface PersonNames {
    suspend fun nameOf(
        scope: Scope,
        name: String,
    ): String?
}

class EngineRequestsRepository(
    private val transport: RecordTransport,
    private val people: PersonNames,
) : RequestsRepository {
    override suspend fun inbox(scope: Scope): RecordResult<Inbox> =
        outcome {
            val page = transport.get(scope, PATH, QUERY).data as? JSONObject ?: throw badResponse("a page")
            val rows = page.optJSONArray("items").objects().mapNotNull(::requestOf)
            val more = page.optString("next_cursor").isNotEmpty() && !page.isNull("next_cursor")
            Inbox(withNames(scope, rows), more)
        }

    override suspend fun get(
        scope: Scope,
        id: String,
    ): RecordResult<ApprovalRequest> =
        outcome {
            val row = transport.get(scope, "$PATH/${encode(id)}").data as? JSONObject
            val found = row?.let(::requestOf) ?: throw badResponse("a request")
            withNames(scope, listOf(found)).single()
        }

    override suspend fun respond(
        scope: Scope,
        request: ApprovalRequest,
        answer: Answer,
        comment: String,
        idempotencyKey: String,
    ): RecordResult<Unit> =
        outcome {
            val assignment = request.answerWith[answer] ?: throw KoraError("not_allowed", "No assignment", FORBIDDEN)
            val meta = JSONObject().put("idempotency_key", idempotencyKey).put("expected_revision", request.revision)
            val body =
                JSONObject()
                    .put("meta", meta)
                    .put("assignment_id", assignment)
                    .put("response", answer.wire)
            if (comment.isNotBlank()) body.put("comment", comment.trim())
            transport.post(scope, "$PATH/${encode(request.id)}/responses", body, idempotencyKey)
            Unit
        }

    private suspend fun withNames(
        scope: Scope,
        rows: List<ApprovalRequest>,
    ): List<ApprovalRequest> {
        val names = rows.map { it.requester }.distinct().associateWith { people.nameOf(scope, it) }
        return rows.map { row -> names[row.requester]?.let { row.copy(requester = it) } ?: row }
    }

    private companion object {
        const val PATH = "/api/v2/requests"
        const val FORBIDDEN = 403
        val QUERY = mapOf("view" to "needs_action", "kind" to "approval", "limit" to "25", "overdue_only" to "false")
    }
}

/** The request in [row], or null when it has no id. Answers need a pending assignment that allows them. */
internal fun requestOf(row: JSONObject): ApprovalRequest? {
    val id = row.optString("id").takeIf { it.isNotEmpty() } ?: return null
    val status = row.optString("status")
    val allowed = row.optJSONArray("allowed_responses").strings().toSet()
    val answers =
        if (status != PENDING) {
            emptyMap()
        } else {
            Answer.entries
                .filter { it.wire in allowed }
                .mapNotNull { answer ->
                    row
                        .optJSONArray("assignments")
                        .objects()
                        .firstOrNull { it.allows(answer) }
                        ?.optString("id")
                        ?.takeIf(String::isNotEmpty)
                        ?.let { answer to it }
                }.toMap()
        }
    val message = row.optString("message")
    val firstLine = message.lineSequence().firstOrNull().orEmpty()
    return ApprovalRequest(
        id = id,
        title = row.optString("title").ifBlank { firstLine },
        message = message.trim(),
        requester = row.optString("requester"),
        createdAt = row.optString("created_at").millis(),
        dueAt = row.optString("due_at").millis(),
        status = status,
        outcome = row.optString("outcome").takeIf { it.isNotEmpty() && !row.isNull("outcome") },
        revision = row.optString("revision"),
        answerWith = answers,
    )
}

private const val PENDING = "pending"

private fun JSONObject.allows(answer: Answer) =
    optString("status") == PENDING && answer.wire in optJSONArray("allowed_responses").strings()

private fun badResponse(what: String) = KoraError("bad_response", "The Engine's answer is not $what")

private fun String.millis(): Long? =
    takeIf(String::isNotEmpty)?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf(String::isNotEmpty) }

private fun encode(segment: String) = URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

private const val HTTP_CONFLICT = 409
private const val HTTP_NOT_FOUND = 404
private val REFUSED = setOf(401, 403)

/** Runs [call] and sorts a [KoraError] into the matching [RecordResult]; cancellation passes through. */
@Suppress("TooGenericExceptionCaught")
private suspend fun <T> outcome(call: suspend () -> T): RecordResult<T> =
    try {
        RecordResult.Ok(call())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: KoraError) {
        when {
            error.code == "network_error" || (error.retryable && error.status == null) -> RecordResult.Offline
            error.status in REFUSED -> RecordResult.Refused(checkNotNull(error.status))
            error.status == HTTP_NOT_FOUND -> RecordResult.NotFound
            error.status == HTTP_CONFLICT -> RecordResult.Conflict
            else -> RecordResult.Failed(error)
        }
    }
