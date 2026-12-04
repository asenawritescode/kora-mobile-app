package com.kora.mobile.feature.records

import com.kora.mobile.core.network.decodeError
import com.kora.mobile.data.records.EngineRecordRepository
import com.kora.mobile.data.records.PageKind
import com.kora.mobile.data.records.RecordReply
import com.kora.mobile.data.records.RecordTransport
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.json.JSONTokener
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * What a page route turns into. The two 404 answers are the Engine's own, saved from a running workspace for the
 * route `/workspace/requests`: no page manifest, and no record type of that name.
 */
@RunWith(RobolectricTestRunner::class)
class PageLoadTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")

    private fun saved(name: String): KoraError {
        val text = checkNotNull(PageLoadTest::class.java.getResource("/requests/$name")) { name }.readText()
        return decodeError(404, JSONTokener(text).nextValue())
    }

    private fun repository(
        manifest: () -> Any,
        schema: (String) -> JSONObject,
    ) = EngineRecordRepository(
        object : RecordTransport {
            override suspend fun get(
                scope: Scope,
                path: String,
                query: Map<String, String>,
            ) = RecordReply(manifest())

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
        },
        { _, type -> schema(type) },
    )

    private fun load(
        route: String,
        repository: EngineRecordRepository,
    ) = runBlocking { loadPage(repository, scope, route) }

    private val expense = Shape.Flat.schema()

    @Test fun aSystemPageWithNoManifestAndNoSchemaIsNotOnThePhoneYet() {
        val repository = repository({ throw saved("manifest-404.json") }) { throw saved("doctype-404.json") }
        assertEquals(PageLoad.NotYet, load("/workspace/requests", repository))
    }

    @Test fun aRecordTypeWithNoManifestIsAList() {
        val repository = repository({ throw saved("manifest-404.json") }) { expense }
        assertEquals(PageLoad.Open(PageKind.List("expense")), load("/workspace/expense", repository))
    }

    @Test fun aComposedPageIsNotOnThePhoneYet() {
        val repository = repository({ JSONObject("""{"route":"/home","layout":"composed"}""") }) { expense }
        assertEquals(PageLoad.NotYet, load("/workspace/home", repository))
    }

    @Test fun aSchemaThatCannotBeReachedStillOpensTheListWhichReportsItself() {
        val down = KoraError("network_error", "down", retryable = true)
        val repository = repository({ throw saved("manifest-404.json") }) { throw down }
        assertEquals(PageLoad.Open(PageKind.List("expense")), load("/workspace/expense", repository))
    }
}
