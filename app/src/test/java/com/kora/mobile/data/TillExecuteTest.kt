package com.kora.mobile.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.contracts.EnginePublishedOperation
import com.kora.mobile.core.contracts.EngineSchemaRef
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.core.security.SessionSecretStore
import com.kora.mobile.data.offline.OfflineRecordRepository
import com.kora.mobile.data.offline.RestRecordDataSource
import com.kora.mobile.domain.model.BusinessScope
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.OperationRef
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.Collections
import java.util.concurrent.ConcurrentLinkedQueue

@RunWith(RobolectricTestRunner::class)
class TillExecuteTest {
    private class Cipher : PayloadCipher {
        override fun encrypt(value: String) = "enc:$value"

        override fun decrypt(encoded: String) = encoded.removePrefix("enc:").takeIf { encoded.startsWith("enc:") }
    }

    private class NoSecrets : SessionSecretStore {
        override fun put(
            key: String,
            value: String,
        ) = Unit

        override fun get(key: String): String? = null

        override fun remove(key: String) = Unit
    }

    /** One request as the Engine saw it. */
    private class Seen(
        val head: List<String>,
        val body: JSONObject,
    ) {
        val path: String get() = URLDecoder.decode(head.first().split(" ")[1], "UTF-8")
        val key: String?
            get() =
                head
                    .firstOrNull { it.startsWith("idempotency-key:", true) }
                    ?.substringAfter(":")
                    ?.trim()
    }

    /** Answers each request with the next scripted (status, body) and records what it received. */
    private class FakeEngine(
        replies: List<Pair<Int, String>>,
    ) {
        val seen: MutableList<Seen> = Collections.synchronizedList(mutableListOf())
        val server = ServerSocket().apply { bind(InetSocketAddress("127.0.0.1", 0)) }
        private val script = ConcurrentLinkedQueue(replies)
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
            val (head, body) = readRequest(socket.getInputStream())
            seen += Seen(head.split("\r\n"), JSONObject(body))
            val (status, payload) = script.poll() ?: (500 to "{}")
            val bytes = payload.toByteArray()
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

        fun close() {
            server.close()
            thread.join(1000)
        }
    }

    private val scope = Scope("i", "http://127.0.0.1:1", "site", "alice", BusinessScope("tenant-a"))
    private val open = OperationRef("pos.core~till~open", "pos.core", emptyMap())
    private val reserve = OperationRef("pos.core~checkout~reserve", "pos.core", emptyMap())
    private val input = JSONObject().put("opening_float", 2000)

    private fun operation(ref: String) =
        EnginePublishedOperation(
            ref,
            "pos.core",
            EngineSchemaRef("$ref.input", 1),
            EngineSchemaRef("$ref.output", 1),
            "available",
            false,
            JSONObject(),
        )

    private val catalog =
        EngineApplicationCatalog(
            4,
            BusinessScope("tenant-a"),
            emptyList(),
            emptyList(),
            emptyList(),
            listOf(operation(open.ref), operation(reserve.ref)),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
        )

    private fun completed(output: String = """{"session":"TS-1"}""") =
        200 to """{"data":{"status":"completed","output":$output}}"""

    private fun withEngine(
        replies: List<Pair<Int, String>>,
        block: suspend (TillRepository, FakeEngine, Scope, KoraDatabase) -> Unit,
    ) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, KoraDatabase::class.java).allowMainThreadQueries().build()
        val engine = FakeEngine(replies)
        try {
            val http = KoraHttpClient(NoSecrets())
            val decoder = EngineContractDecoder.fromAssets(context)
            val offline = OfflineRecordRepository(db, Cipher(), RestRecordDataSource(http), decoder)
            val repository = TillRepository(http, decoder, db.localDao, Cipher(), offline)
            block(repository, engine, scope.copy(origin = "http://127.0.0.1:${engine.server.localPort}"), db)
        } finally {
            db.close()
            engine.close()
        }
    }

    @Test
    fun aCompletedReceiptIsReturnedWithTheKeyedRequest() =
        withEngine(listOf(completed())) { repository, engine, scope, _ ->
            val result = repository.execute(scope, catalog, open, input, "key-1")
            assertEquals("TS-1", (result as ExecuteResult.Completed).output.getString("session"))
            val request = engine.seen.single()
            assertEquals("/s/site/api/v2/modules/operations/pos.core~till~open/execute", request.path)
            assertEquals("key-1", request.key)
            assertEquals("key-1", request.body.getJSONObject("meta").getString("idempotency_key"))
            assertEquals("pos.core~till~open.input", request.body.getJSONObject("input_schema").getString("id"))
            assertEquals(2000, request.body.getJSONObject("input").getInt("opening_float"))
        }

    @Test
    fun aRetryUnderTheSameKeyReachesTheEngineWithThatKey() =
        withEngine(listOf(503 to """{"error":"busy"}""", completed())) { repository, engine, scope, _ ->
            assertEquals(ExecuteResult.NotFinished, repository.execute(scope, catalog, open, input, "key-2"))
            assertTrue(repository.execute(scope, catalog, open, input, "key-2") is ExecuteResult.Completed)
            assertEquals(listOf("key-2", "key-2"), engine.seen.map { it.key })
        }

    @Test
    fun aReceiptThatIsNotCompletedIsRetryable() =
        withEngine(
            listOf(
                200 to """{"data":{"status":"running"}}""",
                200 to """{"data":{"status":"accepted"}}""",
                completed("""{"command":"open","output":{"session":"TS-2"}}"""),
            ),
        ) { repository, engine, scope, _ ->
            assertEquals(ExecuteResult.NotFinished, repository.execute(scope, catalog, open, input, "key-3"))
            assertEquals(ExecuteResult.NotFinished, repository.execute(scope, catalog, open, input, "key-3"))
            val done = repository.execute(scope, catalog, open, input, "key-3") as ExecuteResult.Completed
            assertEquals("TS-2", done.output.getString("session"))
            assertEquals(3, engine.seen.size)
            assertEquals(listOf("key-3"), engine.seen.map { it.key }.distinct())
        }

    @Test
    fun offlineNeedsAConnectionAndNothingIsQueued() =
        withEngine(emptyList()) { repository, engine, scope, db ->
            engine.close()
            assertEquals(ExecuteResult.NeedsConnection, repository.execute(scope, catalog, open, input, "key-4"))
            assertTrue(db.localDao.pendingIntents(scope.key).isEmpty())
        }

    @Test
    fun aRefusalOrARejectedReceiptIsNotRetryable() =
        withEngine(
            listOf(
                422 to """{"error":{"code":"till_open","message":"A till is already open"}}""",
                200 to """{"data":{"status":"rejected","error":{"message":"Counter closed"}}}""",
            ),
        ) { repository, _, scope, _ ->
            val refused = repository.execute(scope, catalog, open, input, "key-5") as ExecuteResult.Refused
            assertEquals("till_open", refused.error.code)
            assertFalse(refused.error.retryable)
            val rejected = repository.execute(scope, catalog, open, input, "key-6") as ExecuteResult.Refused
            assertEquals("Counter closed", rejected.error.message)
            val gone = open.copy(ref = "pos.core~till~gone")
            assertEquals(ExecuteResult.NotPublished, repository.execute(scope, catalog, gone, input, "key-7"))
        }

    @Test
    fun theNumberReserverRunsTheOperationThroughExecute() =
        withEngine(
            listOf(completed("""{"reference":"SALE-2026-00101"}"""), 503 to "{}"),
        ) { repository, engine, scope, _ ->
            val reserver = OperationNumberReserver(repository, scope, catalog, reserve, "till_session")
            assertEquals("SALE-2026-00101", reserver.reserve("till-1", "key-8"))
            val request = engine.seen.single()
            assertEquals("key-8", request.key)
            assertEquals("till-1", request.body.getJSONObject("input").getString("till_session"))
            val error = runCatching { reserver.reserve("till-1", "key-8") }.exceptionOrNull() as KoraError
            assertTrue(error.retryable)
        }
}

private fun readRequest(input: InputStream): Pair<String, String> {
    val head = ByteArrayOutputStream()
    while (!head.toString(Charsets.ISO_8859_1.name()).endsWith("\r\n\r\n")) {
        val byte = input.read()
        check(byte >= 0) { "incomplete request" }
        head.write(byte)
    }
    val text = head.toString(Charsets.ISO_8859_1.name())
    val header = text.split("\r\n").first { it.startsWith("content-length:", ignoreCase = true) }
    val length = header.substringAfter(":").trim().toInt()
    return text to String(input.readNBytes(length), Charsets.UTF_8)
}
