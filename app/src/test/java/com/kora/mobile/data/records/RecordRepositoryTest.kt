package com.kora.mobile.data.records

import com.kora.mobile.data.createTarget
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

/** The repository against the real Engine answers in `resources/records/`, through a fake transport. */
@RunWith(RobolectricTestRunner::class)
class RecordRepositoryTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")

    private class Call(
        val method: String,
        val path: String,
        val query: Map<String, String>,
        val body: JSONObject?,
        val key: String?,
    )

    /** Answers by `<METHOD> <path>` with a fixture and status, the way the HTTP client would (error on non-2xx). */
    private class FakeTransport(
        private val answers: MutableMap<String, Pair<String, Int>> = mutableMapOf(),
    ) : RecordTransport {
        val calls = mutableListOf<Call>()
        var unreachable = false

        fun answer(
            method: String,
            path: String,
            fixture: String,
            status: Int = 200,
        ) {
            answers["$method $path"] = fixture to status
        }

        /** The error the HTTP client builds from an Engine error body. */
        private fun failure(
            root: JSONObject,
            status: Int,
        ): KoraError {
            val error = root.opt("error")
            val obj = error as? JSONObject
            val message = if (error is String) error else obj?.optString("message").orEmpty()
            val code = obj?.optString("code")?.takeIf(String::isNotBlank) ?: "http_$status"
            val field = obj?.optString("field")?.takeIf(String::isNotBlank)
            return KoraError(code, message, status, field, status >= 500)
        }

        private fun reply(
            method: String,
            path: String,
            query: Map<String, String>,
            body: JSONObject?,
            key: String?,
        ): RecordReply {
            calls += Call(method, path, query, body, key)
            if (unreachable) throw KoraError("network_error", "offline", retryable = true)
            val (fixture, status) = answers["$method $path"] ?: Pair("not-found.json", 404)
            val root = JSONTokener(read(fixture)).nextValue() as JSONObject
            if (status !in 200..299) throw failure(root, status)
            val meta = root.optJSONObject("meta")
            val total = if (meta?.has("total") == true) meta.getInt("total") else null
            return RecordReply(root.opt("data") ?: root, total)
        }

        override suspend fun get(
            scope: Scope,
            path: String,
            query: Map<String, String>,
        ) = reply("GET", path, query, null, null)

        override suspend fun post(
            scope: Scope,
            path: String,
            body: JSONObject,
            idempotencyKey: String,
        ) = reply("POST", path, emptyMap(), body, idempotencyKey)

        override suspend fun put(
            scope: Scope,
            path: String,
            body: JSONObject,
            idempotencyKey: String,
        ) = reply("PUT", path, emptyMap(), body, idempotencyKey)
    }

    private val transport = FakeTransport()
    private val repository =
        EngineRecordRepository(transport) { _, type ->
            val fixture =
                when (type) {
                    "product" -> "b/schema.json"
                    "currency" -> "link-target-schema.json"
                    else -> "a/schema.json"
                }
            (JSONTokener(read(fixture)).nextValue() as JSONObject).getJSONObject("data")
        }

    private fun <T> ok(result: RecordResult<T>): T = (result as RecordResult.Ok<T>).value

    private fun <T> run(call: suspend () -> RecordResult<T>) = runBlocking { call() }

    @Test fun listsBothTypesWithTheirTotals() {
        transport.answer("GET", "/api/v1/resource/expense", "a/list.json")
        transport.answer("GET", "/api/v1/resource/product", "b/list.json")
        listOf("expense", "product").forEach { type ->
            val page = ok(run { repository.list(scope, type, RecordQuery(orderBy = "modified desc")) })
            val raw = JSONObject(read("${if (type == "expense") "a" else "b"}/list.json"))
            assertEquals(raw.getJSONArray("data").length(), page.rows.size)
            assertEquals(raw.getJSONObject("meta").getInt("total"), page.total)
            assertFalse(page.hasMore)
        }
        val query = transport.calls.first().query
        assertEquals(mapOf("limit" to "50", "offset" to "0", "order_by" to "modified desc"), query)
    }

    @Test fun pagesFollowTheTotalAndAnEmptyListHasNone() {
        transport.answer("GET", "/api/v1/resource/expense", "a/list-page-1.json")
        val first = ok(run { repository.list(scope, "expense", RecordQuery(limit = 1)) })
        assertTrue(first.hasMore)
        assertEquals(1, RecordQuery(limit = 1).next().offset)
        transport.answer("GET", "/api/v1/resource/supplier", "empty-list.json")
        val empty = ok(run { repository.list(scope, "supplier") })
        assertEquals(0, empty.total)
        assertTrue(empty.rows.isEmpty())
        assertFalse(empty.hasMore)
    }

    @Test fun searchAndFieldsReachTheQuery() {
        transport.answer("GET", "/api/v1/resource/expense", "a/list.json")
        run { repository.list(scope, "expense", RecordQuery(search = " EXPE-0002 ", fields = listOf("name", "payee"))) }
        val query = transport.calls.last().query
        assertEquals("EXPE-0002", query["search"])
        assertEquals("[\"name\",\"payee\"]", query["fields"])
    }

    @Test fun readsTheSchemaAndOneRecordWithItsVersion() {
        transport.answer("GET", "/api/v1/resource/product/PROD-0001", "b/record.json")
        val schema = ok(run { repository.schema(scope, "expense") })
        assertTrue(schema.fields.isNotEmpty())
        val record = ok(run { repository.get(scope, "product", "PROD-0001") })
        assertTrue(record.getString("_version").isNotBlank())
        assertEquals("<nil>", record.getJSONArray("prices").getJSONObject(0).getString("_version"))
    }

    @Test fun pathSegmentsAreEncoded() {
        transport.answer("GET", "/api/v1/resource/Sales%20Invoice/SINV%2F1", "a/record.json")
        ok(run { repository.get(scope, "Sales Invoice", "SINV/1") })
    }

    @Test fun createSendsTheKeyAndARetryUsesTheSameOne() {
        transport.answer("POST", "/api/v1/resource/expense", "a/create-ok.json", 201)
        val body = JSONObject().put("payee", "Someone")
        val first = ok(run { repository.create(scope, "expense", body, "key-1") })
        run { repository.create(scope, "expense", body, "key-1") }
        assertTrue(first.getString("name").isNotBlank())
        assertEquals(listOf("key-1", "key-1"), transport.calls.map { it.key })
    }

    @Test fun updateStripsSystemColumnsAndSendsTheLoadedVersion() {
        transport.answer("PUT", "/api/v1/resource/expense/EXPE-0001", "a/update-ok.json")
        val loaded = JSONObject(read("a/record.json")).getJSONObject("data")
        val version = loaded.getString("_version")
        val result = run { repository.update(scope, UpdateRequest("expense", "EXPE-0001", loaded, version, "key-2")) }
        assertTrue(result is RecordResult.Ok)
        val sent = transport.calls.last().body!!
        listOf("name", "doc_status", "owner", "modified").forEach { assertFalse(it, sent.has(it)) }
        assertEquals(loaded.getString("_version"), sent.getString("_version"))
        assertEquals(loaded.getString("payee"), sent.getString("payee"))
        assertEquals("key-2", transport.calls.last().key)
    }

    @Test fun errorsBecomeOutcomes() {
        transport.answer("POST", "/api/v1/resource/expense", "a/create-error.json", 400)
        transport.answer("POST", "/api/v1/resource/product", "b/create-error-child.json", 400)
        transport.answer("PUT", "/api/v1/resource/expense/EXPE-0001", "a/update-conflict.json", 409)
        transport.answer("PUT", "/api/v1/resource/product/PROD-0001", "b/update-conflict.json", 409)
        transport.answer("GET", "/api/v1/resource/expense/NOPE", "not-found.json", 404)
        transport.answer("GET", "/api/v1/resource/expense", "unauthenticated.json", 401)
        transport.answer("GET", "/api/v1/resource/product", "a/list.json", 403)
        transport.answer("GET", "/api/v1/resource/supplier", "a/list.json", 503)
        val body = JSONObject()
        assertTrue(run { repository.create(scope, "expense", body, "k") } is RecordResult.Invalid)
        assertTrue(run { repository.create(scope, "product", body, "k") } is RecordResult.Invalid)
        val staleExpense = UpdateRequest("expense", "EXPE-0001", body, "v", "k")
        val staleProduct = UpdateRequest("product", "PROD-0001", body, "v", "k")
        assertEquals(RecordResult.Conflict, run { repository.update(scope, staleExpense) })
        assertEquals(RecordResult.Conflict, run { repository.update(scope, staleProduct) })
        assertEquals(RecordResult.NotFound, run { repository.get(scope, "expense", "NOPE") })
        assertEquals(RecordResult.Refused(401), run { repository.list(scope, "expense") })
        assertEquals(RecordResult.Refused(403), run { repository.list(scope, "product") })
        assertTrue(run { repository.list(scope, "supplier") } is RecordResult.Failed)
        val invalid = run { repository.create(scope, "expense", body, "k") } as RecordResult.Invalid
        assertEquals("kernel.VALIDATION_FAILED", invalid.error.code)
        assertEquals(invalid.error.fields, invalid.fields)
    }

    @Test fun anUnreachableEngineIsOffline() {
        transport.unreachable = true
        assertEquals(RecordResult.Offline, run { repository.list(scope, "expense") })
        assertEquals(RecordResult.Offline, run { repository.create(scope, "expense", JSONObject(), "k") })
        assertEquals(RecordResult.Offline, run { repository.pageKind(scope, "/workspace/expense") })
    }

    @Test fun aPageWithoutAManifestIsAPlainList() {
        transport.answer("GET", "/api/v1/page-manifests", "page-manifest-not-found.json", 404)
        val kind = run { repository.pageKind(scope, "/workspace/expense") }
        assertEquals(RecordResult.Ok(PageKind.List("expense")), kind)
        assertEquals(RecordResult.NotFound, run { repository.pageKind(scope, "/workspace/a/b") })
        assertEquals("/expense", transport.calls.first().query["route"])
    }

    @Test fun aMissingManifestOnAPageThatIsNoListLeavesNoNewButtonAndNoError() {
        transport.answer("GET", "/api/v1/page-manifests", "page-manifest-not-found.json", 404)
        assertEquals(RecordResult.NotFound, run { repository.pageKind(scope, "/workspace/a/b") })
        assertNull(runBlocking { repository.createTarget(scope, "/workspace/a/b") })
    }

    @Test fun askingWhatAPageIsTwiceAsksTheEngineOnce() {
        transport.answer("GET", "/api/v1/page-manifests", "page-manifest-not-found.json", 404)
        val first = run { repository.pageKind(scope, "/workspace/expense") }
        val second = run { repository.pageKind(scope, "/workspace/expense") }

        assertEquals(first, second)
        assertEquals(1, transport.calls.size)
    }

    @Test fun aFailedAnswerIsAskedAgain() {
        transport.unreachable = true
        run { repository.pageKind(scope, "/workspace/expense") }
        transport.unreachable = false
        transport.answer("GET", "/api/v1/page-manifests", "page-manifest-not-found.json", 404)
        run { repository.pageKind(scope, "/workspace/expense") }

        val third = run { repository.pageKind(scope, "/workspace/expense") }
        assertEquals(RecordResult.Ok(PageKind.List("expense")), third)
        assertEquals(2, transport.calls.size)
    }

    @Test fun aManifestMeansAComposedPage() {
        transport.answer("GET", "/api/v1/page-manifests", "page-manifest.json")
        val kind = ok(run { repository.pageKind(scope, "/workspace/pos") })
        assertEquals("Page", (kind as PageKind.Composed).layout.getString("kind"))
        assertEquals("/pos", transport.calls.last().query["route"])
    }

    @Test fun linkSearchUsesTheTargetsTitleFieldAndSearchFields() {
        transport.answer("GET", "/api/v1/resource/currency", "link-search.json")
        val options = ok(run { repository.searchLinks(scope, "currency", "KE") })
        assertEquals(listOf(LinkOption("CURR-0001", "KES")), options)
        val query = transport.calls.last().query
        assertEquals("[\"name\",\"code\",\"currency_name\"]", query["fields"])
        assertEquals(mapOf("limit" to "10", "offset" to "0"), query - "fields" - "search")
        assertEquals("KE", query["search"])
        transport.answer("GET", "/api/v1/resource/currency", "link-search-none.json")
        assertTrue(ok(run { repository.searchLinks(scope, "currency", "zzz") }).isEmpty())
    }

    @Test fun linkSearchWithoutATitleFieldLabelsByName() {
        transport.answer("GET", "/api/v1/resource/expense", "link-search.json")
        // the expense schema has a title field that the rows lack: the label falls back to the name
        val options = ok(run { repository.searchLinks(scope, "expense", "") })
        assertEquals("CURR-0001", options.single().label)
        assertNull(transport.calls.last().query["search"])
    }

    @Test fun aJsonNullReadsAsNull() {
        val row = JSONObject("""{"title":null,"amount":0}""")
        assertNull(row.valueOrNull("title"))
        assertNull(row.valueOrNull("missing"))
        assertEquals(0, row.valueOrNull("amount"))
    }

    @Test fun twoTypesOfDifferentShapeDiffer() {
        val a = ok(run { repository.schema(scope, "expense") }).fields.map { it.fieldtype }.toSet()
        val b = ok(run { repository.schema(scope, "product") }).fields.map { it.fieldtype }.toSet()
        assertTrue(a != b)
    }

    private companion object {
        fun read(path: String): String =
            checkNotNull(RecordRepositoryTest::class.java.getResource("/records/$path")) {
                "missing records/$path"
            }.readText()
    }
}
