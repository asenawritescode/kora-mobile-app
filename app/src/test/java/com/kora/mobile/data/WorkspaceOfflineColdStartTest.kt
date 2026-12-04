package com.kora.mobile.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.core.security.SessionSecretStore
import com.kora.mobile.domain.model.BusinessScope
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.TillContractResolver
import com.kora.mobile.domain.till.TillContractResult
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

/** The till opens from a cold start with no network when this user has opened it before. */
@RunWith(RobolectricTestRunner::class)
class WorkspaceOfflineColdStartTest {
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

    /** Not plaintext at rest, so a test can tell the saved copy is not stored in the clear. */
    private class MarkedCipher : PayloadCipher {
        override fun encrypt(value: String) = MARK + value.reversed()

        override fun decrypt(encoded: String) = encoded.removePrefix(MARK).reversed()
    }

    private lateinit var db: KoraDatabase
    private lateinit var server: ServerSocket
    private var port = 0
    private var refusal: Int? = null
    private val route = "/register"

    @Before
    fun start() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, KoraDatabase::class.java).allowMainThreadQueries().build()
        val catalog = text("till/application-catalog.json")
        val manifest = text("till/register-manifest.json")
        server = ServerSocket().apply { bind(InetSocketAddress("127.0.0.1", 0)) }
        port = server.localPort
        Thread {
            while (!server.isClosed) {
                runCatching { server.accept().use { answer(it, catalog, manifest) } }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    private fun answer(
        socket: Socket,
        catalog: String,
        manifest: String,
    ) {
        val reader = socket.getInputStream().bufferedReader()
        val path = reader.readLine().split(' ')[1].substringBefore('?')
        while (reader.readLine().orEmpty().isNotEmpty()) {
            // headers are not needed
        }
        val data =
            when (path) {
                "/api/v2/modules/catalog" -> catalog
                "/api/v1/page-manifests" -> manifest
                else -> "{}"
            }
        val status = refusal ?: if (data == "{}") 404 else 200
        val bytes = JSONObject().put("data", JSONObject(data)).toString().toByteArray()
        val head =
            "HTTP/1.1 $status X\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\n" +
                "Connection: close\r\n\r\n"
        socket.getOutputStream().apply {
            write(head.toByteArray())
            write(bytes)
            flush()
        }
    }

    @After
    fun close() {
        server.close()
        db.close()
    }

    private fun text(path: String) =
        javaClass.classLoader!!.getResourceAsStream(path)!!.use { it.readBytes().toString(Charsets.UTF_8) }

    private fun scope(user: String) =
        Scope("test-instance", "http://127.0.0.1:$port", null, user, BusinessScope("tenant-a"))

    /** A new repository on the same database: what a cold start builds. */
    private fun coldStart(): WorkspaceRepository {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return WorkspaceRepository(
            KoraHttpClient(MemorySecrets()),
            db,
            MarkedCipher(),
            EngineContractDecoder.fromAssets(context),
        )
    }

    private fun openOnline(user: String) =
        runBlocking {
            val repository = coldStart()
            repository.publishedCatalog(scope(user))
            repository.pageManifest(scope(user), route)
        }

    private fun goOffline() {
        server.close()
    }

    @Test
    fun coldStartOfflineWithASavedCopyOpensTheTill() =
        runBlocking {
            openOnline("alice")
            goOffline()
            val repository = coldStart()

            val catalog = repository.publishedCatalog(scope("alice"))
            val manifest = repository.pageManifest(scope("alice"), route)

            assertEquals(JSONObject(text("till/application-catalog.json")).getLong("revision"), catalog.revision)
            assertTrue(TillContractResolver.resolve(manifest, catalog) is TillContractResult.Resolved)
        }

    @Test
    fun savedCopiesAreEncryptedAtRest() =
        runBlocking {
            openOnline("alice")
            val keys = listOf("till:published-catalog", "page-manifest:$route")
            val entries = keys.map { db.localDao.getEntry(scope("alice").key, it) }

            entries.forEach {
                assertNotNull(it)
                assertTrue(it!!.encryptedPayload.startsWith(MARK))
                assertFalse(it.encryptedPayload.contains("business_scope"))
            }
        }

    @Test
    fun noSavedCopyOffline_showsTheExistingProblem() =
        runBlocking {
            goOffline()
            val repository = coldStart()

            val catalogError = failure { repository.publishedCatalog(scope("alice")) }
            val manifestError = failure { repository.pageManifest(scope("alice"), route) }

            assertEquals("network_error", catalogError.code)
            assertEquals("network_error", manifestError.code)
            assertNull(db.localDao.getEntry(scope("alice").key, "till:published-catalog"))
        }

    @Test
    fun savedCopiesAreNotSharedAcrossUsers() =
        runBlocking {
            openOnline("alice")
            goOffline()
            val repository = coldStart()

            assertEquals("network_error", failure { repository.publishedCatalog(scope("bob")) }.code)
            assertEquals("network_error", failure { repository.pageManifest(scope("bob"), route) }.code)
            assertNotNull(repository.publishedCatalog(scope("alice")))
        }

    @Test
    fun aRefusalIsNotAnsweredFromTheSavedCopy() =
        runBlocking {
            openOnline("alice")
            refusal = 403
            val repository = coldStart()

            assertEquals(403, failure { repository.publishedCatalog(scope("alice")) }.status)
            assertEquals(403, failure { repository.pageManifest(scope("alice"), route) }.status)
        }

    private suspend inline fun failure(block: suspend () -> Unit): KoraError {
        try {
            block()
        } catch (error: KoraError) {
            return error
        }
        fail("expected a KoraError")
        throw AssertionError()
    }

    private companion object {
        const val MARK = "sealed:"
    }
}
