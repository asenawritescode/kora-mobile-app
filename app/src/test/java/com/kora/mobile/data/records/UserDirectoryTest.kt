package com.kora.mobile.data.records

import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UserDirectoryTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")

    private class Transport(
        var answer: Any = JSONArray(),
        var failure: KoraError? = null,
    ) : RecordTransport {
        val queries = mutableListOf<Pair<String, Map<String, String>>>()

        override suspend fun get(
            scope: Scope,
            path: String,
            query: Map<String, String>,
        ): RecordReply {
            queries += path to query
            failure?.let { throw it }
            return RecordReply(answer)
        }

        override suspend fun post(
            scope: Scope,
            path: String,
            body: JSONObject,
            idempotencyKey: String,
        ) = error("not used")

        override suspend fun put(
            scope: Scope,
            path: String,
            body: JSONObject,
            idempotencyKey: String,
        ) = error("not used")
    }

    private val people =
        JSONArray(
            """[
                {"name":"u1","full_name":"Grace W","email":"g@x.test"},
                {"name":"u2","full_name":"","email":"j@x.test"}
            ]""",
        )

    @Test fun peopleAreLabelledByNameThenEmail() {
        val transport = Transport(people)
        val found = runBlocking { UserDirectory(transport).search(scope, " gr ") } as RecordResult.Ok
        assertEquals(listOf(LinkOption("u1", "Grace W"), LinkOption("u2", "j@x.test")), found.value)
        val (path, query) = transport.queries.single()
        assertEquals("/api/v1/system/user-directory", path)
        assertEquals(mapOf("limit" to "25", "q" to "gr"), query)
    }

    @Test fun aBlankSearchAsksForTheFirstPage() {
        val transport = Transport(people)
        runBlocking { UserDirectory(transport).search(scope, "") }
        assertEquals(mapOf("limit" to "25"), transport.queries.single().second)
    }

    @Test fun oneStoredNameIsFoundOrNot() {
        val directory = UserDirectory(Transport(people))
        assertEquals("Grace W", ((runBlocking { directory.find(scope, "u1") }) as RecordResult.Ok).value?.label)
        assertNull(((runBlocking { directory.find(scope, "gone") }) as RecordResult.Ok).value)
    }

    @Test fun anUnreachableEngineIsOfflineAndAnythingElseFailed() {
        val offline = Transport(failure = KoraError("network_error", "x", retryable = true))
        assertTrue(runBlocking { UserDirectory(offline).search(scope, "") } is RecordResult.Offline)
        val broken = Transport(failure = KoraError("http_500", "x", 500, retryable = true))
        assertTrue(runBlocking { UserDirectory(broken).search(scope, "") } is RecordResult.Failed)
    }
}
