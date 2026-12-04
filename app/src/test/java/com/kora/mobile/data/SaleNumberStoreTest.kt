package com.kora.mobile.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EnginePublishedOperation
import com.kora.mobile.core.contracts.EngineSchemaRef
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.core.security.SessionSecretStore
import com.kora.mobile.domain.model.BusinessScope
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URLDecoder

@RunWith(RobolectricTestRunner::class)
class SaleNumberStoreTest {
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

    /** Hands out consecutive blocks like the Engine, one per distinct key; a repeated key gets the same block. */
    private class FakeReserver : NumberReserver {
        val keys = mutableListOf<String>()
        var failing = false
        var empty = false
        private val byKey = mutableMapOf<String, String>()
        private var nextStart = 1

        override suspend fun reserve(
            tillSession: String,
            idempotencyKey: String,
        ): String {
            keys += idempotencyKey
            if (failing) throw KoraError("network_error", "offline", retryable = true)
            if (empty) return ""
            return byKey.getOrPut(idempotencyKey) {
                "SALE-2026-%05d".format(nextStart).also { nextStart += BLOCK_SIZE }
            }
        }
    }

    private val scope = Scope("i", "http://127.0.0.1:1", "site", "alice", BusinessScope("tenant-a"))
    private val till = "till-1"

    private fun withDatabase(block: suspend (KoraDatabase) -> Unit) =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = Room.inMemoryDatabaseBuilder(context, KoraDatabase::class.java).allowMainThreadQueries().build()
            try {
                block(db)
            } finally {
                db.close()
            }
        }

    private fun store(db: KoraDatabase) = SaleNumberStore(db.localDao, Cipher())

    private suspend fun SaleNumberStore.nextSale(): String {
        setCurrent(scope, null)
        return (ensureCurrent(scope, till) as SaleNumber.Assigned).sale
    }

    @Test
    fun blockIsReadFromTheFirstSaleName() {
        val cases =
            mapOf(
                "SALE-2026-00001" to NumberBlock(till, "SALE-2026-", 5, 1, 50),
                " A7 " to NumberBlock(till, "A", 1, 7, 56),
                "0099" to NumberBlock(till, "", 4, 99, 148),
                "SALE-" to null,
                "" to null,
            )
        cases.forEach { (first, expected) -> assertEquals(first, expected, NumberBlock.from(till, first)) }
    }

    @Test
    fun numbersKeepTheirWidthAndRunInOrder() =
        withDatabase { db ->
            val store = store(db)
            store.refill(scope, till, FakeReserver())
            val sales = (1..3).map { store.nextSale() }
            assertEquals(listOf("SALE-2026-00001", "SALE-2026-00002", "SALE-2026-00003"), sales)
        }

    @Test
    fun numbersNeverRepeatAcrossRestart() =
        withDatabase { db ->
            val first = store(db)
            first.refill(scope, till, FakeReserver())
            val before = (1..2).map { first.nextSale() }
            val restarted = store(db)
            val after = (1..2).map { restarted.nextSale() }
            assertEquals(4, (before + after).toSet().size)
            assertEquals("SALE-2026-00003", after.first())
        }

    @Test
    fun theOpenSaleKeepsItsNumberUntilItIsCleared() =
        withDatabase { db ->
            val store = store(db)
            store.refill(scope, till, FakeReserver())
            val one = store.ensureCurrent(scope, till)
            assertEquals(one, store.ensureCurrent(scope, till))
            assertEquals(one, store(db).ensureCurrent(scope, till))
            store.setCurrent(scope, null)
            assertNull(store.current(scope))
            assertTrue(store.ensureCurrent(scope, till) != one)
        }

    @Test
    fun aFailedRefillIsRepeatedUnderTheSameKeyAndStoresOneBlock() =
        withDatabase { db ->
            val reserver = FakeReserver().apply { failing = true }
            val store = store(db)
            assertTrue(store.refill(scope, till, reserver) is RefillResult.Failed)
            reserver.failing = false
            assertEquals(RefillResult.Added(BLOCK_SIZE), store(db).refill(scope, till, reserver))
            assertEquals(2, reserver.keys.size)
            assertEquals(1, reserver.keys.toSet().size)
            assertEquals(RefillResult.NotNeeded, store.refill(scope, till, reserver))
            assertEquals(2, reserver.keys.size)
            assertEquals(NumberSupply.Ready(BLOCK_SIZE), store.supply(scope, till).first())
        }

    @Test
    fun concurrentRefillsReserveOneBlock() =
        withDatabase { db ->
            val reserver = FakeReserver()
            val store = store(db)
            val results =
                coroutineScope {
                    (1..4).map { async { store.refill(scope, till, reserver) } }.awaitAll()
                }
            assertEquals(1, results.count { it is RefillResult.Added })
            assertEquals(1, reserver.keys.size)
            assertEquals(NumberSupply.Ready(BLOCK_SIZE), store.supply(scope, till).first())
        }

    @Test
    fun anEmptyAnswerAddsNothingAndLaterTriesUseAFreshKey() =
        withDatabase { db ->
            val reserver = FakeReserver().apply { empty = true }
            val store = store(db)
            assertEquals(RefillResult.NothingReserved, store.refill(scope, till, reserver))
            assertEquals(RefillResult.NothingReserved, store.refill(scope, till, reserver))
            assertEquals(2, reserver.keys.toSet().size)
            assertEquals(NumberSupply.Exhausted, store.supply(scope, till).first())
        }

    @Test
    fun offlineUsesTheRemainingBlockThenShowsOutOfNumbers() =
        withDatabase { db ->
            val store = store(db)
            val reserver = FakeReserver()
            store.refill(scope, till, reserver)
            reserver.failing = true
            val supplies = mutableListOf<NumberSupply>()
            repeat(BLOCK_SIZE) {
                store.nextSale()
                supplies += store.supply(scope, till).first()
            }
            assertEquals(NumberSupply.Ready(BLOCK_SIZE - 1), supplies.first())
            assertEquals(NumberSupply.Low(LOW_WATER), supplies[BLOCK_SIZE - 1 - LOW_WATER])
            assertEquals(NumberSupply.Exhausted, supplies.last())
            assertTrue(store.refill(scope, till, reserver) is RefillResult.Failed)
            store.setCurrent(scope, null)
            assertEquals(SaleNumber.OutOfNumbers, store.ensureCurrent(scope, till))
            reserver.failing = false
            assertTrue(store.refill(scope, till, reserver) is RefillResult.Added)
            assertEquals("SALE-2026-00051", store.nextSale())
        }

    @Test
    fun lowSupplyAsksForAnotherBlockAndNumbersContinueFromIt() =
        withDatabase { db ->
            val store = store(db)
            val reserver = FakeReserver()
            store.refill(scope, till, reserver)
            repeat(BLOCK_SIZE - LOW_WATER) { store.nextSale() }
            assertEquals(NumberSupply.Low(LOW_WATER), store.supply(scope, till).first())
            assertEquals(RefillResult.Added(LOW_WATER + BLOCK_SIZE), store.refill(scope, till, reserver))
            val rest = (1..LOW_WATER + 1).map { store.nextSale() }
            assertEquals("SALE-2026-00041", rest.first())
            assertEquals("SALE-2026-00051", rest.last())
        }

    @Test
    fun scopesAndTillsKeepSeparateNumbers() =
        withDatabase { db ->
            val store = store(db)
            store.refill(scope, till, FakeReserver())
            val other = scope.copy(userId = "bob")
            assertEquals(SaleNumber.OutOfNumbers, store.ensureCurrent(other, till))
            assertEquals(SaleNumber.OutOfNumbers, store.ensureCurrent(scope, "till-2"))
            assertEquals(NumberSupply.Exhausted, store.supply(scope, "till-2").first())
        }

    @Test
    fun receiptReferenceIsReadFromTheDeclaredOutput() {
        fun receipt(
            status: String,
            output: JSONObject?,
        ) = JSONObject().put("status", status).apply { output?.let { put("output", it) } }
        val flat = JSONObject().put("reference", "SALE-2026-00001")
        val nested = JSONObject().put("command", "reserve").put("output", flat)
        assertEquals("SALE-2026-00001", reservedReference(receipt("completed", flat)))
        assertEquals("SALE-2026-00001", reservedReference(receipt("completed", nested)))
        assertEquals("", reservedReference(receipt("completed", JSONObject().put("reference", JSONObject.NULL))))
        assertEquals("", reservedReference(receipt("completed", null)))
        listOf(receipt("running", null), receipt("accepted", null)).forEach {
            val error = runCatching { reservedReference(it) }.exceptionOrNull() as KoraError
            assertTrue(error.retryable)
        }
    }

    @Test
    fun operationReserverSendsTheKeyedExecuteRequestWithTheSessionInput() =
        runBlocking {
            val server = ServerSocket().apply { bind(InetSocketAddress("127.0.0.1", 0)) }
            var head = ""
            var body = JSONObject()
            val thread =
                Thread {
                    server.accept().use { socket ->
                        val request = readRequest(socket.getInputStream())
                        head = request.first
                        body = JSONObject(request.second)
                        val receipt = """{"data":{"status":"completed","output":{"reference":"SALE-2026-00101"}}}"""
                        val bytes = receipt.toByteArray()
                        socket.getOutputStream().apply {
                            write(
                                (
                                    "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n" +
                                        "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                                ).toByteArray(),
                            )
                            write(bytes)
                            flush()
                        }
                    }
                }.apply { start() }
            val operation =
                EnginePublishedOperation(
                    "pos.core~checkout~reserve",
                    "pos.core",
                    EngineSchemaRef("reserve.input", 1),
                    EngineSchemaRef("reserve.output", 1),
                    "available",
                    false,
                    JSONObject(),
                )
            val reserver =
                OperationNumberReserver(
                    KoraHttpClient(NoSecrets()),
                    scope.copy(origin = "http://127.0.0.1:${server.localPort}"),
                    operation,
                    "till_session",
                )
            val first = reserver.reserve("till-1", "key-1")
            thread.join(2000)
            server.close()
            assertEquals("SALE-2026-00101", first)
            val lines = head.lines()
            assertEquals("POST", lines.first().split(" ")[0])
            val path = URLDecoder.decode(lines.first().split(" ")[1], "UTF-8")
            assertEquals("/s/site/api/v2/modules/operations/pos.core~checkout~reserve/execute", path)
            assertTrue(lines.any { it.equals("Idempotency-Key: key-1", ignoreCase = true) })
            assertEquals("key-1", body.getJSONObject("meta").getString("idempotency_key"))
            assertEquals("reserve.input", body.getJSONObject("input_schema").getString("id"))
            assertEquals("till-1", body.getJSONObject("input").getString("till_session"))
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
}
