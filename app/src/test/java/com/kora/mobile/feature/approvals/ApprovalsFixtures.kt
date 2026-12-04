package com.kora.mobile.feature.approvals

import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.requests.Answer
import com.kora.mobile.data.requests.ApprovalRequest
import com.kora.mobile.data.requests.Inbox
import com.kora.mobile.data.requests.RequestsRepository
import com.kora.mobile.data.requests.requestOf
import com.kora.mobile.domain.model.Scope
import org.json.JSONObject
import org.json.JSONTokener

internal object ApprovalsFixtures {
    val scope = Scope("instance", "https://example.test", "shop", "alice")

    /** Noon on 4 December 2026, the moment the lists are read. */
    const val NOW = 1_796_385_600_000L

    private fun data(name: String): JSONObject {
        val url = checkNotNull(ApprovalsFixtures::class.java.getResource("/requests/$name")) { "missing $name" }
        val text = url.readText()
        return (JSONTokener(text).nextValue() as JSONObject).getJSONObject("data")
    }

    /** The two requests of `inbox.json`: one this person may answer, one they may not. */
    val inbox: List<ApprovalRequest> =
        data("inbox.json").getJSONArray("items").let { rows ->
            (0 until rows.length()).mapNotNull { requestOf(rows.getJSONObject(it)) }.map {
                it.copy(requester = if (it.id == "req_01") "Joseph Kariuki" else "Wanjiru Muthoni")
            }
        }

    val resolved: ApprovalRequest = requestOf(data("request-resolved.json"))!!.copy(requester = "Joseph Kariuki")
}

/** A [RequestsRepository] that answers what the test sets and records what it was asked. */
internal class FakeRequests(
    var inbox: RecordResult<Inbox> = RecordResult.Ok(Inbox(ApprovalsFixtures.inbox, more = false)),
    var detail: RecordResult<ApprovalRequest> = RecordResult.Ok(ApprovalsFixtures.inbox.first()),
    var answer: RecordResult<Unit> = RecordResult.Ok(Unit),
) : RequestsRepository {
    class Sent(
        val id: String,
        val answer: Answer,
        val comment: String,
        val key: String,
    )

    val sent = mutableListOf<Sent>()
    var reads = 0
    var detailReads = 0

    override suspend fun inbox(scope: Scope): RecordResult<Inbox> {
        reads += 1
        return inbox
    }

    override suspend fun get(
        scope: Scope,
        id: String,
    ): RecordResult<ApprovalRequest> {
        detailReads += 1
        return detail
    }

    override suspend fun respond(
        scope: Scope,
        request: ApprovalRequest,
        answer: Answer,
        comment: String,
        idempotencyKey: String,
    ): RecordResult<Unit> {
        sent += Sent(request.id, answer, comment, idempotencyKey)
        return this.answer
    }
}
