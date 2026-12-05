package com.kora.mobile.feature.till

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.core.security.SessionSecretStore
import com.kora.mobile.data.TillRepository
import com.kora.mobile.data.offline.OfflineRecordRepository
import com.kora.mobile.data.offline.RestRecordDataSource
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.model.BusinessScope
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.DraftLine
import com.kora.mobile.domain.till.HeldStamp
import com.kora.mobile.domain.till.SaleDraft
import com.kora.mobile.domain.till.SaleInputs
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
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

/** The desk's choice for a write: saved on the device when the Engine allows it offline, run online when not. */
@RunWith(RobolectricTestRunner::class)
class HeldDeskTest {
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

    /** Answers each request with the next scripted (status, body), and keeps the request paths. */
    private class Engine(
        replies: List<Pair<Int, String>>,
    ) {
        val paths: MutableList<String> = Collections.synchronizedList(mutableListOf())
        val server = ServerSocket().apply { bind(InetSocketAddress("127.0.0.1", 0)) }
        private val script = ConcurrentLinkedQueue(replies)
        private val thread =
            Thread {
                while (!server.isClosed) runCatching { server.accept().use(::answer) }
            }.apply {
                isDaemon = true
                start()
            }

        private fun answer(socket: Socket) {
            val requestLine = readHead(socket.getInputStream()).substringBefore("\r\n")
            paths += URLDecoder.decode(requestLine.split(" ")[1], "UTF-8")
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

        private fun readHead(input: InputStream): String {
            val head = ByteArrayOutputStream()
            while (!head.toString(Charsets.ISO_8859_1.name()).endsWith("\r\n\r\n")) head.write(input.read())
            val text = head.toString(Charsets.ISO_8859_1.name())
            val length =
                text
                    .split("\r\n")
                    .first { it.startsWith("content-length:", ignoreCase = true) }
                    .substringAfter(":")
                    .trim()
                    .toInt()
            input.readNBytes(length)
            return text
        }

        fun close() {
            server.close()
            thread.join(1000)
        }
    }

    private class DeskDb(
        val db: KoraDatabase,
        val scope: Scope,
    ) {
        suspend fun pending() = db.localDao.pendingIntents(scope.key)
    }

    private val session = JSONObject(mapOf("name" to "TS-1", "register" to "REG-1", "location" to "Main"))
    private val limitText = "20 held sales is the most for one till. Recall or delete one first."

    /** A desk over a real repository; [hold] and [delete] say whether the Engine allows each offline. */
    private fun withDesk(
        hold: Boolean,
        delete: Boolean,
        replies: List<Pair<Int, String>> = emptyList(),
        block: suspend (RepositoryTillDesk, Engine, DeskDb) -> Unit,
    ) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, KoraDatabase::class.java).allowMainThreadQueries().build()
        val engine = Engine(replies)
        try {
            val http = KoraHttpClient(NoSecrets())
            val decoder = EngineContractDecoder.fromAssets(context)
            val offline = OfflineRecordRepository(db, Cipher(), RestRecordDataSource(http), decoder)
            val repository = TillRepository(http, decoder, db.localDao, Cipher(), offline)
            val published = TillFixtures.catalog()
            val eligible =
                published.copy(
                    operations =
                        published.operations.map {
                            when {
                                it.operationRef.endsWith("~hold_sale") -> it.copy(offlineEligible = hold)
                                it.operationRef.endsWith("~delete_held_sale") -> it.copy(offlineEligible = delete)
                                else -> it
                            }
                        },
                )
            val contract = TillFixtures.contract()
            val inputs = SaleInputs(eligible, contract.operations.recordSale, contract.saleContext)
            val origin = "http://127.0.0.1:${engine.server.localPort}"
            val scope = Scope("i", origin, "site", "alice", BusinessScope("tenant-a"))
            val desk = RepositoryTillDesk(repository, scope, eligible, contract, session, inputs)
            block(desk, engine, DeskDb(db, scope))
        } finally {
            db.close()
            engine.close()
        }
    }

    private fun holdInput(): JSONObject {
        val contract = TillFixtures.contract()
        val inputs = SaleInputs(TillFixtures.catalog(), contract.operations.recordSale, contract.saleContext)
        val row = JSONObject().put("name", "unga").put("item_name", "Unga").put("price", "230")
        val draft =
            SaleDraft(
                lines = listOf(DraftLine(row, 1)),
                total = Money(230),
                number = "S-0430",
                currency = TillFixtures.currency,
            )
        return inputs.hold(
            contract.operations.holdSale!!,
            draft,
            session,
            HeldStamp("2026-11-18T07:58:00Z"),
        )
    }

    @Test
    fun aHoldTheEngineAllowsOfflineIsSavedOnTheDeviceEvenWithNoConnection() =
        withDesk(hold = true, delete = true) { desk, engine, db ->
            engine.close()
            val result = desk.save(SaleWrite.Hold, holdInput(), "key-1")
            assertEquals(SaveResult.Saved(sent = false), result)
            assertEquals(1, db.pending().size)
        }

    @Test
    fun aHoldTheEngineDoesNotAllowOfflineIsNeverQueued() =
        withDesk(hold = false, delete = true) { desk, engine, db ->
            engine.close()
            assertEquals(SaveResult.NeedsConnection, desk.save(SaleWrite.Hold, holdInput(), "key-2"))
            assertTrue(db.pending().isEmpty())
        }

    @Test
    fun theEnginesLimitRefusalComesBackWordForWord() =
        withDesk(
            hold = false,
            delete = true,
            replies = listOf(200 to """{"data":{"status":"rejected","error":{"message":"$limitText"}}}"""),
        ) { desk, engine, _ ->
            assertEquals(SaveResult.Refused(limitText, "rejected"), desk.save(SaleWrite.Hold, holdInput(), "key-3"))
            assertTrue(engine.paths.single().endsWith("/operations/pos.core~pos.checkout~hold_sale/execute"))
        }

    @Test
    fun aDeleteRunsOnlineWhenTheEngineDoesNotAllowItOffline() =
        withDesk(
            hold = true,
            delete = false,
            replies = listOf(200 to """{"data":{"status":"completed","output":{"reference":"S-0425"}}}"""),
        ) { desk, engine, _ ->
            assertEquals(SaveResult.Saved(sent = true), desk.delete("S-0425", "key-4"))
            assertTrue(engine.paths.single().endsWith("/operations/pos.core~pos.checkout~delete_held_sale/execute"))
        }
}
