package com.kora.mobile.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.contracts.decodeApplicationCatalog
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.core.security.SessionSecretStore
import com.kora.mobile.data.offline.IntentDisplay
import com.kora.mobile.data.offline.OfflineRecordRepository
import com.kora.mobile.data.offline.RestRecordDataSource
import com.kora.mobile.domain.model.BusinessScope
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.OperationRef
import com.kora.mobile.domain.till.QueryRef
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class TillRepositoryTest {
    private val decrypts = AtomicInteger()

    private inner class Cipher : PayloadCipher {
        override fun encrypt(value: String) = "enc:$value"

        override fun decrypt(encoded: String): String? {
            decrypts.incrementAndGet()
            return encoded.removePrefix("enc:").takeIf { encoded.startsWith("enc:") }
        }
    }

    private class NoSecrets : SessionSecretStore {
        override fun put(
            key: String,
            value: String,
        ) = Unit

        override fun get(key: String): String? = null

        override fun remove(key: String) = Unit
    }

    /** Serves three pages of rows by cursor; [status] other than 200 answers every read with that error. */
    private class FakeEngine {
        val cursors: MutableList<String?> = Collections.synchronizedList(mutableListOf())
        val server = ServerSocket().apply { bind(InetSocketAddress("127.0.0.1", 0)) }

        @Volatile var status = 200
        private val thread =
            Thread {
                while (!server.isClosed) {
                    runCatching { server.accept().use(::answer) }
                }
            }.apply {
                isDaemon = true
                start()
            }

        private fun answer(socket: Socket) {
            val request = JSONObject(readBody(socket.getInputStream()))
            val cursor = request.optString("cursor").takeIf(String::isNotBlank)
            cursors += cursor
            if (status !=
                200
            ) {
                return reply(socket, JSONObject().put("error", JSONObject().put("message", "no")), status)
            }
            val index = listOf(null, "c2", "c3").indexOf(cursor)
            val rows = JSONArray()
            (0 until 2).forEach { n ->
                val row = JSONObject().put("id", "r${index * 2 + n}")
                if (n == 0) row.put("cashier_name", "Amina") else row.put("cashier_name", JSONObject.NULL)
                rows.put(row)
            }
            val page = JSONObject().put("data", rows).put("as_of", "2026-12-04T10:00:00Z").put("freshness", "fresh")
            if (index < 2) page.put("next_cursor", listOf("c2", "c3")[index])
            reply(socket, JSONObject().put("data", page), 200)
        }

        fun close() {
            server.close()
            thread.join(1000)
        }
    }

    private val scope = Scope("i", "http://127.0.0.1:1", "site", "alice", BusinessScope("tenant-a"))
    private val items = QueryRef("inv.core", "items", listOf("id"), emptyList(), 2)
    private val sale = OperationRef("pos.core~sales~record", "pos.core", emptyMap())

    private fun withRepository(block: suspend (TillRepository, FakeEngine, KoraDatabase, Scope) -> Unit) =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = Room.inMemoryDatabaseBuilder(context, KoraDatabase::class.java).allowMainThreadQueries().build()
            val engine = FakeEngine()
            try {
                val http = KoraHttpClient(NoSecrets())
                val decoder = EngineContractDecoder.fromAssets(context)
                val offline = OfflineRecordRepository(db, Cipher(), RestRecordDataSource(http), decoder)
                val repository = TillRepository(http, decoder, db.localDao, Cipher(), offline)
                block(repository, engine, db, scope.copy(origin = "http://127.0.0.1:${engine.server.localPort}"))
            } finally {
                db.close()
                engine.close()
            }
        }

    @Test
    fun cataloguePagesAreReadInOrderByCursorAndSaved() =
        withRepository { repository, engine, _, scope ->
            val loaded = repository.load(scope, catalog(), items) as RowsLoad.Loaded
            assertEquals(listOf("r0", "r1", "r2", "r3", "r4", "r5"), loaded.rows.map { it.getString("id") })
            assertEquals(false, loaded.fromCache)
            assertEquals(listOf(null, "c2", "c3"), engine.cursors)
            assertEquals(6, repository.observe(scope, items).first().size)
        }

    @Test
    fun unreachableEngineIsAnsweredFromTheSavedCopy() =
        withRepository { repository, engine, _, scope ->
            val online = repository.load(scope, catalog(), items) as RowsLoad.Loaded
            engine.status = 503
            val offline = repository.load(scope, catalog(), items) as RowsLoad.Loaded
            assertTrue(offline.fromCache)
            assertEquals(online.rows.map { it.toString() }, offline.rows.map { it.toString() })
        }

    @Test
    fun anEngineRefusalIsNotHiddenBySavedRows() =
        withRepository { repository, engine, _, scope ->
            repository.load(scope, catalog(), items)
            engine.status = 403
            assertTrue(repository.load(scope, catalog(), items) is RowsLoad.Failed)
            assertEquals(RowsLoad.NotPublished, repository.load(scope, catalog(), items.copy(name = "gone")))
        }

    @Test
    fun savedRowsAreIsolatedByActorAndInput() =
        withRepository { repository, engine, _, scope ->
            repository.load(scope, catalog(), items)
            engine.status = 503
            val other = scope.copy(userId = "bob")
            assertEquals(RowsLoad.Unavailable, repository.load(other, catalog(), items))
            assertEquals(RowsLoad.Unavailable, repository.load(scope, catalog(), items, JSONObject().put("q", "x")))
        }

    @Test
    fun aSaleIsQueuedOncePerKeyAndEachNewKeyIsOneMoreSale() =
        withRepository { repository, _, db, scope ->
            val key = newIntentKey()
            val first = repository.queue(scope, catalog(), sale, JSONObject().put("amount", 3), key)
            val again = repository.queue(scope, catalog(), sale, JSONObject().put("amount", 3), key)
            assertTrue(first is QueueResult.Queued)
            assertEquals((first as QueueResult.Queued).localId, (again as QueueResult.AlreadyQueued).localId)
            assertEquals(1, db.localDao.pendingIntents(scope.key).size)
            assertEquals(
                key,
                db.localDao
                    .pendingIntents(scope.key)
                    .single()
                    .idempotencyKey,
            )
            repository.queue(scope, catalog(), sale, JSONObject().put("amount", 3), newIntentKey())
            val state = repository.queueState(scope).first()
            assertEquals(2, state.waiting)
            assertEquals(0, state.needsReview)
        }

    @Test
    fun theDisplayDataIsStoredAtQueueTimeAndTheListNeverDecrypts() =
        withRepository { repository, _, db, scope ->
            val input = JSONObject().put("amount", 3)
            repository.queue(scope, catalog(), sale, input, newIntentKey(), IntentDisplay("S-0431", 1240, "KES"))
            repository.queue(scope, catalog(), sale, input, newIntentKey())
            val stored = db.localDao.pendingIntents(scope.key)
            assertEquals(listOf("S-0431", null), stored.map { it.displayNumber })
            assertEquals(listOf<Long?>(1240, null), stored.map { it.displayTotalMinor })
            assertEquals(listOf<String?>("KES", null), stored.map { it.displayCurrency })
            val before = decrypts.get()
            val writes = repository.queueState(scope).first().writes
            assertEquals(IntentDisplay("S-0431", 1240, "KES"), writes[0].display)
            assertNull(writes[1].display)
            assertEquals(before, decrypts.get())
        }

    @Test
    fun unpublishedOperationOrBadInputIsRejectedAndNothingIsSaved() =
        withRepository { repository, _, db, scope ->
            val unknown = sale.copy(ref = "pos.core~sales~gone")
            assertEquals(
                QueueResult.Rejected,
                repository.queue(scope, catalog(), unknown, JSONObject().put("amount", 3), newIntentKey()),
            )
            assertEquals(
                QueueResult.Rejected,
                repository.queue(scope, catalog(), sale, JSONObject().put("wrong", 1), newIntentKey()),
            )
            assertTrue(db.localDao.pendingIntents(scope.key).isEmpty())
        }

    @Test
    fun cashierNameIsOptional() {
        val rows = JSONObject("""{"a":"x","cashier_name":null,"b":""}""")
        assertEquals("x", rows.textOrNull("a"))
        assertNull(rows.textOrNull("cashier_name"))
        assertNull(rows.textOrNull("b"))
        assertNull(rows.textOrNull("absent"))
    }

    private fun catalog(): EngineApplicationCatalog {
        fun ref(id: String) = JSONObject().put("id", id).put("version", 1)

        fun schema(id: String) = JSONObject().put("ref", ref(id)).put("schema", JSONObject().put("type", "object"))
        val saleInput =
            JSONObject()
                .put("ref", ref("sale.input"))
                .put(
                    "schema",
                    JSONObject()
                        .put("type", "object")
                        .put("required", JSONArray().put("amount"))
                        .put("properties", JSONObject().put("amount", JSONObject().put("type", "integer"))),
                )
        val query =
            JSONObject()
                .put("owner_module_id", "inv.core")
                .put("name", "items")
                .put("route", "/api/v1/modules/inv.core/queries/items")
                .put("input_schema", ref("q.input"))
                .put("output_schema", ref("q.output"))
                .put("scope_policy", "tenant_shared")
                .put("allowed_fields", JSONArray().put("id"))
                .put("page_limit", 2)
                .put("capability", "inv.read")
                .put("presentation", JSONObject())
        val operation =
            JSONObject()
                .put("operation_ref", sale.ref)
                .put("owner_module_id", "pos.core")
                .put("input_schema", ref("sale.input"))
                .put("output_schema", ref("sale.output"))
                .put("availability", "available")
                .put("offline_eligible", true)
                .put("capability", "sales.write")
                .put("operation", "record")
                .put("permissions", JSONArray())
                .put("presentation", JSONObject())
        val json =
            JSONObject()
                .put("revision", 4)
                .put("business_scope", JSONObject().put("tenant_id", "tenant-a").put("kind", "tenant"))
                .put("modules", JSONArray())
                .put("published_queries", JSONArray().put(query))
                .put("published_projections", JSONArray())
                .put("published_operations", JSONArray().put(operation))
                .put(
                    "schemas",
                    JSONArray()
                        .put(saleInput)
                        .put(schema("sale.output"))
                        .put(schema("q.input"))
                        .put(schema("q.output")),
                ).put("allowed_entity_choices", JSONArray())
                .put("available_scopes", JSONArray())
                .put("blockers", JSONArray())
        return EngineContractDecoder
            .fromAssets(ApplicationProvider.getApplicationContext())
            .decodeApplicationCatalog(json.toString())
    }
}

private fun reply(
    socket: Socket,
    value: JSONObject,
    status: Int,
) {
    val bytes = value.toString().toByteArray()
    socket.getOutputStream().apply {
        write(
            (
                "HTTP/1.1 $status X\r\nContent-Type: application/json\r\n" +
                    "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
            ).toByteArray(),
        )
        write(bytes)
        flush()
    }
}

private fun readBody(input: InputStream): String {
    val stream = BufferedInputStream(input)
    val headers = ByteArrayOutputStream()
    val marker = byteArrayOf(13, 10, 13, 10)
    var matched = 0
    while (matched < marker.size) {
        val byte = stream.read()
        check(byte >= 0) { "incomplete request" }
        headers.write(byte)
        matched =
            if (byte == marker[matched].toInt()) {
                matched + 1
            } else if (byte == marker[0].toInt()) {
                1
            } else {
                0
            }
    }
    val length =
        headers
            .toString(Charsets.ISO_8859_1.name())
            .split("\r\n")
            .firstOrNull { it.startsWith("content-length:", true) }
            ?.substringAfter(':')
            ?.trim()
            ?.toIntOrNull() ?: 0
    val body = ByteArray(length)
    var offset = 0
    while (offset < length) {
        val count = stream.read(body, offset, length - offset)
        check(count >= 0) { "incomplete body" }
        offset += count
    }
    return body.toString(Charsets.UTF_8)
}
