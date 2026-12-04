package com.kora.mobile.data.requests

import com.kora.mobile.data.records.RecordReply
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.records.RecordTransport
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.json.JSONTokener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The request inbox against the Engine's answers: `resources/requests/` holds them (see each file's origin). */
@RunWith(RobolectricTestRunner::class)
class RequestsRepositoryTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")

    private class Call(
        val method: String,
        val path: String,
        val query: Map<String, String>,
        val body: JSONObject?,
        val key: String?,
    )

    private class FakeTransport(
        private val answer: (String, String) -> Any,
    ) : RecordTransport {
        val calls = mutableListOf<Call>()

        override suspend fun get(
            scope: Scope,
            path: String,
            query: Map<String, String>,
        ): RecordReply {
            calls += Call("GET", path, query, null, null)
            return RecordReply(answer("GET", path))
        }

        override suspend fun post(
            scope: Scope,
            path: String,
            body: JSONObject,
            idempotencyKey: String,
        ): RecordReply {
            calls += Call("POST", path, emptyMap(), body, idempotencyKey)
            return RecordReply(answer("POST", path))
        }

        override suspend fun put(
            scope: Scope,
            path: String,
            body: JSONObject,
            idempotencyKey: String,
        ): RecordReply = error("not used")
    }

    private fun fixture(name: String): Any {
        val text = checkNotNull(javaClass.getResource("/requests/$name")) { "missing $name" }.readText()
        return (JSONTokener(text).nextValue() as JSONObject).get("data")
    }

    private fun repository(
        transport: FakeTransport,
        people: Map<String, String> = mapOf("joseph.kariuki" to "Joseph Kariuki"),
    ) = EngineRequestsRepository(transport) { _, name -> people[name] }

    private fun inbox(transport: FakeTransport) =
        (runBlocking { repository(transport).inbox(scope) } as RecordResult.Ok).value

    @Test fun asksForTheApprovalsWaitingForThisPerson() {
        val transport = FakeTransport { _, _ -> fixture("inbox-empty.json") }
        inbox(transport)
        val call = transport.calls.single()
        assertEquals("/api/v2/requests", call.path)
        assertEquals("needs_action", call.query["view"])
        assertEquals("approval", call.query["kind"])
        assertEquals("25", call.query["limit"])
    }

    @Test fun anEmptyInboxIsAnEmptyList() {
        val page = inbox(FakeTransport { _, _ -> fixture("inbox-empty.json") })
        assertTrue(page.items.isEmpty())
        assertFalse(page.more)
    }

    @Test fun readsTitleWhoWhenAndTheAnswersThisPersonMayGive() {
        val page = inbox(FakeTransport { _, _ -> fixture("inbox.json") })
        val first = page.items.first()
        assertEquals("req_01", first.id)
        assertEquals("Travel advance for Joseph", first.title)
        assertEquals("Joseph Kariuki", first.requester)
        assertEquals(1_796_372_100_123L, first.createdAt)
        assertEquals(1_796_558_400_000L, first.dueAt)
        assertEquals("3", first.revision)
        assertEquals(mapOf(Answer.Approve to "asg_a", Answer.Reject to "asg_a"), first.answerWith)
        assertTrue(first.canDecide)
        assertTrue(page.more)
    }

    @Test fun noButtonsWhenTheEngineAllowsNoAnswer() {
        val second = inbox(FakeTransport { _, _ -> fixture("inbox.json") }).items[1]
        assertFalse(second.canDecide)
        assertEquals("wanjiru", second.requester)
        assertNull(second.dueAt)
        assertEquals("", second.message)
    }

    @Test fun aResolvedRequestCannotBeAnsweredAgain() {
        val transport = FakeTransport { _, _ -> fixture("request-resolved.json") }
        val found = (runBlocking { repository(transport).get(scope, "req_01") } as RecordResult.Ok).value
        assertEquals("approved", found.outcome)
        assertEquals("resolved", found.status)
        assertFalse(found.canDecide)
        assertEquals("/api/v2/requests/req_01", transport.calls.single().path)
    }

    @Test fun anAnswerNamesTheAssignmentTheRevisionAndTheKey() {
        val transport = FakeTransport { _, _ -> fixture("receipt.json") }
        val request = inbox(FakeTransport { _, _ -> fixture("inbox.json") }).items.first()
        val result =
            runBlocking { repository(transport).respond(scope, request, Answer.Reject, " Not this month ", "key-1") }
        assertEquals(RecordResult.Ok(Unit), result)
        val call = transport.calls.single()
        assertEquals("/api/v2/requests/req_01/responses", call.path)
        assertEquals("key-1", call.key)
        val body = call.body!!
        assertEquals("asg_a", body.getString("assignment_id"))
        assertEquals("reject", body.getString("response"))
        assertEquals("Not this month", body.getString("comment"))
        assertEquals("3", body.getJSONObject("meta").getString("expected_revision"))
        assertEquals("key-1", body.getJSONObject("meta").getString("idempotency_key"))
    }

    @Test fun anApprovalSendsNoCommentWhenThereIsNone() {
        val transport = FakeTransport { _, _ -> fixture("receipt.json") }
        val request = inbox(FakeTransport { _, _ -> fixture("inbox.json") }).items.first()
        runBlocking { repository(transport).respond(scope, request, Answer.Approve, "", "key-2") }
        val body = transport.calls.single().body!!
        assertFalse(body.has("comment"))
    }

    @Test fun anAnswerTheEngineDoesNotAllowIsNeverSent() {
        val transport = FakeTransport { _, _ -> fixture("receipt.json") }
        val request = inbox(FakeTransport { _, _ -> fixture("inbox.json") }).items[1]
        val result = runBlocking { repository(transport).respond(scope, request, Answer.Approve, "", "key-3") }
        assertTrue(result is RecordResult.Refused)
        assertTrue(transport.calls.isEmpty())
    }

    @Test fun failuresAreSortedByWhatThePersonCanDoAboutThem() {
        val cases =
            mapOf(
                KoraError("network_error", "down", retryable = true) to RecordResult.Offline,
                KoraError("x", "no", status = 403) to RecordResult.Refused(403),
                KoraError("NOT_FOUND", "request not found", status = 404) to RecordResult.NotFound,
                KoraError("STALE_SUBJECT", "changed", status = 409) to RecordResult.Conflict,
            )
        for ((error, expected) in cases) {
            val transport = FakeTransport { _, _ -> throw error }
            assertEquals(error.code, expected, runBlocking { repository(transport).get(scope, "req_01") })
        }
        val broken = FakeTransport { _, _ -> throw KoraError("boom", "x", status = 500) }
        assertTrue(runBlocking { repository(broken).inbox(scope) } is RecordResult.Failed)
    }
}
