package com.kora.mobile.core.network

import com.kora.mobile.core.security.SessionSecretStore
import com.kora.mobile.domain.model.BusinessScope
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
class EventStreamTest {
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

    private lateinit var server: ServerSocket

    @Volatile
    private var request = ""

    @Volatile
    private var status = 200

    private val secrets = MemorySecrets()

    /** Answers every connection with [status] and one event, recording the request head. */
    @Before fun start() {
        server = ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                // The client may hang up before the reply is written; that is not a failure of the test.
                runCatching {
                    socket.use {
                        val input = it.getInputStream().bufferedReader()
                        val head = generateSequence { input.readLine() }.takeWhile { line -> line.isNotEmpty() }
                        request = head.toList().joinToString("\n")
                        val body = "id: 1\ndata: {\"type\":\"change\"}\n\n"
                        val reply = "HTTP/1.1 $status X\r\nContent-Type: text/event-stream\r\nConnection: close\r\n\r\n"
                        it.getOutputStream().write((reply + if (status == 200) body else "").toByteArray())
                    }
                }
            }
        }
    }

    @After fun stop() = server.close()

    private fun header(name: String): String? =
        request
            .lines()
            .firstOrNull { it.startsWith("$name:", ignoreCase = true) }
            ?.substringAfter(":")
            ?.trim()

    private fun scope(entity: String? = null): Scope {
        val business = entity?.let { BusinessScope("shop", "legal_entity", it) } ?: BusinessScope("shop")
        return Scope("instance", "http://127.0.0.1:${server.localPort}", "shop", "alice", business)
    }

    @Test
    fun streamSendsTheSessionTheEntityAndStreamHeaders() {
        val scope = scope(entity = "entity-1")
        SessionCookieJar(secrets).save(scope, listOf("kora_sid=abc; Path=/; HttpOnly"))
        val client = KoraHttpClient(secrets)
        val reader = runBlocking { client.openEventStream(scope, "/api/v1/system/realtime", mapOf("after" to "7")) }
        val lines = reader.use { it.readLines() }

        assertEquals("GET /s/shop/api/v1/system/realtime?after=7 HTTP/1.1", request.lines().first())
        assertEquals("text/event-stream", header("Accept"))
        assertEquals("kora_sid=abc", header("Cookie"))
        assertEquals("entity-1", header("X-Kora-Legal-Entity-ID"))
        assertEquals(listOf("id: 1", "data: {\"type\":\"change\"}", ""), lines)
    }

    @Test
    fun streamWithoutLegalEntityOrSessionSendsNeither() {
        runBlocking { KoraHttpClient(secrets).openEventStream(scope(), "/api/v1/system/realtime") }.close()
        assertNull(header("X-Kora-Legal-Entity-ID"))
        assertNull(header("Cookie"))
    }

    @Test
    fun refusedStreamThrowsTheStatus() {
        for (refused in listOf(401, 403, 503)) {
            status = refused
            val error =
                assertThrows(KoraError::class.java) {
                    runBlocking { KoraHttpClient(secrets).openEventStream(scope(), "/api/v1/system/realtime") }
                }
            assertEquals(refused, error.status)
        }
    }
}
