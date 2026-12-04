package com.kora.mobile.feature.till

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.core.security.SessionSecretStore
import com.kora.mobile.data.CurrencyRepository
import com.kora.mobile.data.OperationNumberReserver
import com.kora.mobile.data.QueueStatus
import com.kora.mobile.data.QueuedWrite
import com.kora.mobile.data.SaleNumberStore
import com.kora.mobile.data.TillRepository
import com.kora.mobile.data.WorkspaceRepository
import com.kora.mobile.data.offline.OfflineRecordRepository
import com.kora.mobile.data.offline.RestRecordDataSource
import com.kora.mobile.domain.model.BusinessScope
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.SaleInputs
import com.kora.mobile.domain.till.TillContractResolver
import com.kora.mobile.domain.till.TillContractResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections

/**
 * The whole offline cold start: a phone that opened the till online once, then starts the app again with no network.
 * Every object is built fresh over the same database, so only saved copies can answer.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TillOfflineColdStartTest {
    private class MemorySecrets : SessionSecretStore {
        private val values = mutableMapOf<String, String>()

        override fun put(
            key: String,
            value: String,
        ) {
            values[key] = value
        }

        override fun get(key: String): String? = values[key]

        override fun remove(key: String) {
            values.remove(key)
        }
    }

    private class MarkedCipher : PayloadCipher {
        override fun encrypt(value: String) = "sealed:" + value.reversed()

        override fun decrypt(encoded: String) = encoded.removePrefix("sealed:").reversed()
    }

    /** Answers every read the till makes; [session] is what `my_session` returns. */
    private class FakeEngine(
        private val session: List<JSONObject>,
    ) {
        val server = ServerSocket().apply { bind(InetSocketAddress("127.0.0.1", 0)) }
        val paths: MutableList<String> = Collections.synchronizedList(mutableListOf())

        init {
            Thread {
                while (!server.isClosed) {
                    runCatching { server.accept().use(::answer) }
                }
            }.apply {
                isDaemon = true
                start()
            }
        }

        private fun answer(socket: Socket) {
            val reader = socket.getInputStream().bufferedReader()
            val path = reader.readLine().split(' ')[1].substringBefore('?')
            var length = 0
            while (true) {
                val line = reader.readLine().orEmpty()
                if (line.isEmpty()) break
                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    length = line.substringAfter(':').trim().toInt()
                }
            }
            reader.skip(length.toLong())
            paths += path
            val body = JSONObject().put("data", reply(path)).toString().toByteArray()
            val head =
                "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n" +
                    "Connection: close\r\n\r\n"
            socket.getOutputStream().apply {
                write(head.toByteArray())
                write(body)
                flush()
            }
        }

        private fun reply(path: String): Any =
            when {
                path.endsWith("/modules/catalog") -> JSONObject(text("till/application-catalog.json"))
                path.endsWith("/page-manifests") -> JSONObject(text("till/register-manifest.json"))
                path.endsWith("/system/settings") ->
                    JSONObject().put("currency", "KES").put("currency_precision", 0)
                path.endsWith("/queries/my_session") -> page(session)
                path.endsWith("/queries/item_search") -> page(TillSaleRows.catalogue().items)
                path.endsWith("/queries/item_stock") -> page(TillSaleRows.catalogue().stock)
                path.endsWith("/queries/item_categories") -> page(emptyList())
                path.endsWith("/queries/my_registers") ->
                    page(listOf(FakeOpening.counter("REG-1", "Counter 1")))
                path.endsWith("/queries/last_close") -> page(emptyList())
                path.contains("reserve_numbers") ->
                    JSONObject()
                        .put("status", "completed")
                        .put("output", JSONObject().put("reference", "SALE-00101"))
                else -> JSONObject()
            }

        private fun page(rows: List<JSONObject>) =
            JSONObject().put("data", JSONArray(rows)).put("as_of", "2026-12-04T10:00:00Z").put("freshness", "fresh")
    }

    /** What one app start builds: the repositories, the saved-copy reads and the till view model. */
    private class ColdStart(
        val gate: SessionGateViewModel,
        val till: () -> TillViewModel,
        val waiting: suspend () -> List<QueuedWrite>,
    )

    private lateinit var db: KoraDatabase
    private lateinit var scope: Scope
    private val route = "/register"
    private val sessionRow =
        JSONObject(mapOf("name" to "TS-1", "register" to "REG-1", "location" to "Main", "shift" to "SH-1"))

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, KoraDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        db.close()
    }

    /** Builds everything the till route builds, fresh, against the engine at [port]. */
    private suspend fun start(port: Int): ColdStart {
        val context = ApplicationProvider.getApplicationContext<Context>()
        scope = Scope("i", "http://127.0.0.1:$port", null, "alice", BusinessScope("tenant-a"))
        val http = KoraHttpClient(MemorySecrets())
        val cipher = MarkedCipher()
        val decoder = EngineContractDecoder.fromAssets(context)
        val workspace = WorkspaceRepository(http, db, cipher, decoder)
        val catalog = workspace.publishedCatalog(scope)
        val manifest = workspace.pageManifest(scope, route)
        val contract = (TillContractResolver.resolve(manifest, catalog) as TillContractResult.Resolved).contract
        val currency = CurrencyRepository(http, db, cipher).currency(scope)!!
        val offline = OfflineRecordRepository(db, cipher, RestRecordDataSource(http), decoder)
        val repository = TillRepository(http, decoder, db.localDao, cipher, offline)
        val opening = RepositoryTillOpening(repository, scope, catalog, contract)
        val setup = OpeningSetup(contract.operations.open, emptyList(), currency, "Amina")
        val gate = SessionGateViewModel(opening, setup)
        val till = {
            val reserve = contract.operations.reserveNumbers
            val inputKeys = reserve?.inputs?.keys.orEmpty()
            val inputKey = inputKeys.singleOrNull()
            val field = inputKey?.let(contract.saleContext::get)
            val tillName = field?.let { sessionRow.optString(it) }.orEmpty()
            val reserver = reserve?.let { OperationNumberReserver.of(repository, scope, catalog, it) }
            val numbers = StoreSaleNumbers(SaleNumberStore(db.localDao, cipher), scope, tillName, reserver)
            val parts =
                TillParts(
                    currency = currency,
                    session = sessionRow,
                    inputs = SaleInputs(catalog, contract.operations.recordSale, contract.saleContext),
                    recordSale = contract.operations.recordSale,
                    holdSale = contract.operations.holdSale,
                    bindings = contract.finderBindings,
                    locationField = contract.saleContext["location"],
                )
            TillViewModel(RepositoryTillDesk(repository, scope, catalog, contract), numbers, parts)
        }
        return ColdStart(gate, till) { repository.queueState(scope).first().writes }
    }

    private suspend fun <T> kotlinx.coroutines.flow.StateFlow<T>.await(done: (T) -> Boolean): T =
        withTimeout(TIMEOUT_MS) { first(done) }

    @Test
    fun coldStartOfflineWalksFromAppStartThroughTheOpenTillToOneQueuedSale() =
        runBlocking {
            val engine = FakeEngine(listOf(sessionRow))
            val online = start(engine.server.localPort)
            online.gate.state.await { it is SessionGateState.Open }
            online.till().state.await { !it.loading }
            engine.server.close()

            val cold = start(engine.server.localPort)
            val opened = cold.gate.state.await { it !is SessionGateState.Checking } as SessionGateState.Open
            assertEquals("TS-1", opened.session.getString("name"))
            assertNull(opened.openedFloat)

            val till = cold.till()
            // The saved items show first; the chip turns Offline once the Engine read has failed.
            val ready = till.state.await { !it.loading && it.connection == TillConnection.Offline }
            assertFalse(ready.loadFailed)
            assertEquals(TillConnection.Offline, ready.connection)
            val item = ready.finder.shelf.first()
            till.onAdd(item)
            val withLine = till.state.await { it.sale.lines.isNotEmpty() }
            assertEquals("SALE-00101", (withLine.sale.number as com.kora.mobile.data.SaleNumber.Assigned).sale)
            till.onReview()
            till.onTakePayment()
            till.onCashGiven("1000")
            till.onTakeCash()
            val done = till.state.await { it.step == SaleStep.Done }
            assertEquals(TillConnection.Offline, done.connection)

            val queued = cold.waiting()
            assertEquals(1, queued.size)
            assertTrue(queued.single().operationRef.endsWith("record_sale"))
            assertEquals(QueueStatus.Waiting, queued.single().status)
            assertTrue(engine.paths.none { it.contains("open_session") })
        }

    @Test
    fun noSavedSessionOfflineNeverOpensATill() =
        runBlocking {
            val engine = FakeEngine(emptyList())
            val online = start(engine.server.localPort)
            assertTrue(online.gate.state.await { it !is SessionGateState.Checking } is SessionGateState.Opening)
            engine.server.close()

            val cold = start(engine.server.localPort)
            val state = cold.gate.state.await { it !is SessionGateState.Checking }

            assertEquals(SessionGateState.Problem(GateProblem.CannotCheck), state)
            assertTrue(cold.waiting().isEmpty())
            assertTrue(engine.paths.none { it.contains("open_session") })
        }

    @Test
    fun nothingSavedAtAllOffline_failsAtSetupWithTheNetworkError() =
        runBlocking {
            val engine = FakeEngine(emptyList()).also { it.server.close() }
            val error = runCatching { start(engine.server.localPort) }.exceptionOrNull()

            assertEquals("network_error", (error as KoraError).code)
        }

    private companion object {
        const val TIMEOUT_MS = 20_000L

        fun text(path: String) =
            TillOfflineColdStartTest::class.java.classLoader!!
                .getResourceAsStream(path)!!
                .use { it.readBytes().toString(Charsets.UTF_8) }
    }
}
