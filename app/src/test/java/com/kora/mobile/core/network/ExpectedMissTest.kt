package com.kora.mobile.core.network

import com.kora.mobile.domain.model.KoraError
import org.json.JSONTokener
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class ExpectedMissTest {
    private fun answer(
        status: Int,
        body: String,
    ) = decodeError(status, JSONTokener(body).nextValue())

    private val manifestMiss =
        checkNotNull(javaClass.getResource("/records/page-manifest-not-found.json")).readText()

    @Test fun aMissingPageManifestIsAnAnswerNotAWarning() {
        val cases =
            listOf(
                "manifest 404 fixture" to answer(404, manifestMiss),
                "other 404 code" to answer(404, """{"error":{"code":"kernel.NOT_FOUND","message":"gone"}}"""),
                "plain 404" to answer(404, """{"error":"not found"}"""),
                "manifest code on a 500" to answer(500, manifestMiss),
                "manifest 401" to answer(401, manifestMiss),
            )
        val expected = listOf(true, false, false, false, false)
        assertEquals(expected, cases.map { (_, error) -> isExpectedMiss(error) })
    }

    @Test fun otherFailuresStillWarn() {
        assertEquals(false, isExpectedMiss(IOException("down")))
        assertEquals(false, isExpectedMiss(KoraError("network_error", "x", retryable = true)))
    }
}
