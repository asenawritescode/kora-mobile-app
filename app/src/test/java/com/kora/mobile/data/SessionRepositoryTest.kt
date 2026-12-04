package com.kora.mobile.data

import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.SessionSecretStore
import com.kora.mobile.domain.model.InstanceConfig
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections

@RunWith(RobolectricTestRunner::class)
class SessionRepositoryTest {
    private class Reply(
        val status: Int,
        val body: String,
        val cookies: List<String> = emptyList(),
    )

    private class MemorySecrets : SessionSecretStore {
        val values = mutableMapOf<String, String>()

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

    private class MemorySession : SessionMemory {
        var saved: RememberedSession? = null

        override fun load() = saved

        override fun save(session: RememberedSession) {
            saved = session
        }

        override fun clear() {
            saved = null
        }
    }

    private class Instances(
        private val origin: String,
    ) : WorkspaceInstances {
        var tenant: String? = null

        override fun current() = tenant?.let { InstanceConfig("instance", origin, it, "Zana") }

        override fun open(tenant: String): InstanceConfig {
            this.tenant = tenant
            return current()!!
        }
    }

    private val requests = Collections.synchronizedList(mutableListOf<String>())
    private val bodies = Collections.synchronizedList(mutableListOf<String>())
    private val cookieHeaders = Collections.synchronizedList(mutableListOf<String?>())
    private var signInReply = Reply(200, SIGN_IN_OK)
    private var handoffReply =
        Reply(
            200,
            """{"data":{"name":"mary@shop.test","email":"mary@shop.test","full_name":"Mary W","roles":["Cashier"]}}""",
            listOf("kora_sid=sid-1; Path=/; HttpOnly", "kora_csrf=csrf-1; Path=/"),
        )
    private lateinit var server: ServerSocket
    private lateinit var origin: String
    private lateinit var secrets: MemorySecrets
    private lateinit var memory: MemorySession
    private lateinit var instances: Instances
    private lateinit var repository: SessionRepository

    @Before fun start() {
        server = ServerSocket().apply { bind(InetSocketAddress("127.0.0.1", 0)) }
        Thread {
            while (!server.isClosed) runCatching { server.accept().use(::serve) }
        }.apply {
            isDaemon = true
            start()
        }
        origin = "http://127.0.0.1:${server.localPort}"
        secrets = MemorySecrets()
        memory = MemorySession()
        instances = Instances(origin)
        repository = SessionRepository(CloudAuthClient(origin), KoraHttpClient(secrets), instances, memory)
    }

    @After fun stop() {
        server.close()
    }

    private fun serve(socket: Socket) {
        val (line, headers, body) = readRequest(socket.getInputStream())
        val path = line.split(' ')[1]
        requests += "${line.substringBefore(' ')} $path"
        bodies += body
        cookieHeaders += headers["cookie"]
        val reply =
            when {
                path == "/api/cloud/auth/signin" -> signInReply
                path.endsWith("/api/auth/cloud/handoff") -> handoffReply
                else -> Reply(200, "{}")
            }
        val bytes = reply.body.toByteArray()
        val head =
            StringBuilder(
                "HTTP/1.1 ${reply.status} Reply\r\nContent-Type: application/json\r\n" +
                    "Content-Length: ${bytes.size}\r\nConnection: close\r\n",
            )
        reply.cookies.forEach { head.append("Set-Cookie: $it\r\n") }
        socket.getOutputStream().apply {
            write((head.append("\r\n")).toString().toByteArray())
            write(bytes)
            flush()
        }
    }

    private fun readRequest(input: InputStream): Triple<String, Map<String, String>, String> {
        fun line(): String {
            val out = StringBuilder()
            while (true) {
                val c = input.read()
                if (c < 0 || c == '\n'.code) return out.toString().trimEnd('\r')
                out.append(c.toChar())
            }
        }
        val first = line()
        val headers = mutableMapOf<String, String>()
        while (true) {
            val h = line()
            if (h.isEmpty()) break
            headers[h.substringBefore(':').lowercase()] = h.substringAfter(':').trim()
        }
        val body =
            ByteArray(headers["content-length"]?.toInt() ?: 0).also {
                var n = 0
                while (n <
                    it.size
                ) {
                    n += input.read(it, n, it.size - n)
                }
            }
        return Triple(first, headers, body.decodeToString())
    }

    @Test fun signsInWithCloudThenRedeemsTheCodeOnTheTenantSite() =
        runBlocking {
            repository.signIn("mary@shop.test", "secret")
            val state = repository.state.value as SessionState.SignedIn
            assertEquals(listOf("POST /api/cloud/auth/signin", "POST /s/shop-1/api/auth/cloud/handoff"), requests)
            assertTrue(bodies[0].contains("\"email\":\"mary@shop.test\""))
            assertEquals("""{"code":"code-1"}""", bodies[1])
            assertEquals("shop-1", state.scope.siteRef)
            assertEquals("mary@shop.test", state.scope.userId)
            assertEquals(listOf("Cashier"), state.user.roles)
            assertEquals("Mary W", memory.saved?.user?.fullName)
            assertEquals("instance", memory.saved?.instanceId)
            assertTrue(secrets.values.keys.any { it.endsWith("_mary@shop.test") })
        }

    @Test fun sessionCookieFromTheHandoffIsSentOnTheNextRequestAndSignOutClearsIt() =
        runBlocking {
            repository.signIn("mary@shop.test", "secret")
            repository.signOut()
            assertEquals("POST /s/shop-1/api/auth/logout", requests.last())
            assertTrue(cookieHeaders.last()!!.contains("kora_sid=sid-1"))
            assertEquals(SessionState.SignedOut, repository.state.value)
            assertNull(memory.saved)
            assertTrue(secrets.values.isEmpty())
        }

    @Test fun signOutWorksWhenTheEngineCannotBeReached() =
        runBlocking {
            repository.signIn("mary@shop.test", "secret")
            server.close()
            repository.signOut()
            assertEquals(SessionState.SignedOut, repository.state.value)
            assertTrue(secrets.values.isEmpty())
        }

    @Test fun cloudAnswersMapToOneStateEach() =
        runBlocking {
            val cases =
                listOf(
                    Reply(
                        401,
                        """{"error":"invalid credentials"}""",
                    ) to SessionState.Failed(SignInFailure.WrongDetails),
                    Reply(202, """{"status":"workspace_provisioning"}""") to SessionState.Preparing,
                    Reply(403, """{"code":"workspace.none","retryable":false}""") to
                        SessionState.Failed(SignInFailure.NoWorkspace),
                    Reply(503, """{"retryable":true}""") to SessionState.Failed(SignInFailure.Unavailable),
                    Reply(200, """{"tenant_id":"","handoff_code":""}""") to
                        SessionState.Failed(SignInFailure.Unexpected),
                )
            for ((reply, expected) in cases) {
                requests.clear()
                signInReply = reply
                repository.signIn("mary@shop.test", "secret")
                assertEquals("status ${reply.status}", expected, repository.state.value)
                assertEquals(listOf("POST /api/cloud/auth/signin"), requests)
            }
        }

    @Test fun cloudHostnameIsUsedWhenThereIsNoTenantId() =
        runBlocking {
            signInReply = Reply(200, """{"hostname":"shop.example.test","handoff_code":"code-2"}""")
            repository.signIn("mary@shop.test", "secret")
            assertEquals("POST /s/shop.example.test/api/auth/cloud/handoff", requests.last())
        }

    @Test fun offlineCloudIsReportedAsOffline() =
        runBlocking {
            server.close()
            repository.signIn("mary@shop.test", "secret")
            assertEquals(SessionState.Failed(SignInFailure.Offline), repository.state.value)
        }

    @Test fun engineHandoffFailuresAreMapped() =
        runBlocking {
            val cases =
                listOf(
                    Reply(401, """{"error":"handoff code is invalid or expired"}""") to SignInFailure.Unexpected,
                    Reply(503, """{"error":{"code":"auth.cloud_handoff_unconfigured","message":"x"}}""") to
                        SignInFailure.Unavailable,
                    Reply(200, """{"data":{}}""") to SignInFailure.Unexpected,
                )
            for ((reply, expected) in cases) {
                handoffReply = reply
                repository.signIn("mary@shop.test", "secret")
                assertEquals("status ${reply.status}", SessionState.Failed(expected), repository.state.value)
                assertNull(memory.saved)
                assertTrue(secrets.values.isEmpty())
            }
        }

    @Test fun restoreBringsBackTheLastPersonWithoutTheNetwork() =
        runBlocking {
            memory.saved = RememberedSession(SessionUser("mary@shop.test", "mary@shop.test", "Mary W"), "instance")
            repository.restore()
            assertEquals(SessionState.SignedOut, repository.state.value)
            instances.open("shop-1")
            memory.saved = RememberedSession(SessionUser("mary@shop.test", "mary@shop.test", "Mary W"), "instance")
            repository.restore()
            assertEquals("shop-1", (repository.state.value as SessionState.SignedIn).scope.siteRef)
            assertTrue(requests.isEmpty())
        }

    @Test fun restoreForgetsAPersonWhoseInstanceIsNotTheCurrentOne() =
        runBlocking {
            instances.open("shop-1")
            memory.saved = RememberedSession(SessionUser("mary@shop.test", "", ""), "another-instance")
            repository.restore()
            assertEquals(SessionState.SignedOut, repository.state.value)
            assertNull(memory.saved)
            assertTrue(requests.isEmpty())
        }

    private companion object {
        const val SIGN_IN_OK =
            """{"user":{"id":"u1"},"organization_id":"o1","tenant_id":"shop-1",""" +
                """"hostname":"shop.example.test","handoff_code":"code-1"}"""
    }
}
