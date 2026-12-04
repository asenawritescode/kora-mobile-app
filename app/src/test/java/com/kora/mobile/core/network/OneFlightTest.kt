package com.kora.mobile.core.network

import com.kora.mobile.core.security.SessionSecretStore
import com.kora.mobile.domain.model.BusinessScope
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections

/** Identical reads that overlap share one request; anything else is sent as asked. */
@RunWith(RobolectricTestRunner::class)
class OneFlightTest {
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

    /** Answers each request after [SLOW_MS] with the request line it saw, and records the request lines. */
    private class SlowEngine {
        val server = ServerSocket().apply { bind(InetSocketAddress("127.0.0.1", 0)) }
        val requests: MutableList<String> = Collections.synchronizedList(mutableListOf())

        init {
            Thread {
                while (!server.isClosed) {
                    runCatching { server.accept().let { socket -> Thread { socket.use(::answer) }.start() } }
                }
            }.apply {
                isDaemon = true
                start()
            }
        }

        private fun answer(socket: Socket) {
            val reader = socket.getInputStream().bufferedReader()
            val line = reader.readLine().substringBeforeLast(' ')
            var length = 0
            while (true) {
                val header = reader.readLine().orEmpty()
                if (header.isEmpty()) break
                if (header.startsWith("Content-Length:", ignoreCase = true)) {
                    length = header.substringAfter(':').trim().toInt()
                }
            }
            reader.skip(length.toLong())
            requests += line
            Thread.sleep(SLOW_MS)
            val body = JSONObject().put("data", JSONObject().put("asked", line)).toString().toByteArray()
            val head =
                "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n" +
                    "Connection: close\r\n\r\n"
            socket.getOutputStream().apply {
                write(head.toByteArray())
                write(body)
                flush()
            }
        }
    }

    private val engine = SlowEngine()
    private val http = KoraHttpClient(MemorySecrets())
    private val scope =
        Scope("i", "http://127.0.0.1:${engine.server.localPort}", null, "alice", BusinessScope("tenant-a"))

    @After fun close() = engine.server.close()

    @Test
    fun fiveIdenticalReadsAtOnceMakeOneRequest() =
        runBlocking {
            val query = mapOf("route" to "/pos")
            val reads = (1..5).map { async { http.getResponse(scope, "/api/v1/page-manifests", query) } }
            val answers = reads.awaitAll()

            assertEquals(1, engine.requests.size)
            assertEquals(1, answers.map { (it.body as JSONObject).getString("asked") }.toSet().size)
            assertNotSame("each caller gets its own copy to read", answers[0].body, answers[1].body)
        }

    @Test
    fun differentReadsAreNotMerged() =
        runBlocking {
            val a = async { http.get(scope, "/api/v1/page-manifests", mapOf("route" to "/pos")) }
            val b = async { http.get(scope, "/api/v1/page-manifests", mapOf("route" to "/sell")) }
            val c = async { http.get(scope, "/api/v1/system/settings") }
            listOf(a, b, c).awaitAll()

            assertEquals(3, engine.requests.size)
        }

    @Test
    fun aReadAfterTheFirstFinishedAsksAgain() =
        runBlocking {
            http.get(scope, "/api/v1/system/settings")
            http.get(scope, "/api/v1/system/settings")

            assertEquals(2, engine.requests.size)
        }

    @Test
    fun writesAreNeverShared() =
        runBlocking {
            val body = JSONObject().put("input", JSONObject())
            val sent = (1..3).map { async { http.post(scope, "/api/v2/modules/operations/x/execute", body, "key-1") } }
            sent.awaitAll()

            assertEquals(3, engine.requests.size)
        }

    private companion object {
        const val SLOW_MS = 300L
    }
}
