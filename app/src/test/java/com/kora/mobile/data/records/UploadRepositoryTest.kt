package com.kora.mobile.data.records

import com.kora.mobile.core.network.MultipartBody
import com.kora.mobile.core.network.UploadFile
import com.kora.mobile.core.network.decodeError
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.json.JSONTokener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream

/** The upload repository over a fake transport: the real upload answer, and the Engine's own refusals. */
@RunWith(RobolectricTestRunner::class)
class UploadRepositoryTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private val file = UploadFile("fixture.png", "image/png", ByteArray(100) { it.toByte() })
    private val target = UploadTarget("Attach Image", "image/*")

    private class Sent(
        val path: String,
        val parts: Map<String, String>,
    )

    private fun fixture(path: String): JSONObject {
        val text = checkNotNull(javaClass.getResource("/records/$path")) { "missing $path" }.readText()
        return JSONTokener(text).nextValue() as JSONObject
    }

    /** A transport that answers with [answer], or throws what the HTTP client throws for [failure]. */
    private fun repo(
        sent: MutableList<Sent> = mutableListOf(),
        failure: KoraError? = null,
        answer: Any = fixture("upload.json").opt("data")!!,
        progress: List<Float> = listOf(0f, 0.5f, 1f),
    ) = EngineUploadRepository { _, path, parts, _, onProgress ->
        sent += Sent(path, parts)
        progress.forEach(onProgress)
        failure?.let { throw it }
        answer
    }

    private fun upload(
        repository: UploadRepository,
        onProgress: (Float) -> Unit = {},
    ) = runBlocking { repository.upload(scope, file, target, onProgress) }

    @Test
    fun successReturnsThePathTheFieldStores() {
        val sent = mutableListOf<Sent>()
        val seen = mutableListOf<Float>()
        val result = upload(repo(sent), seen::add) as UploadResult.Stored
        assertEquals("/api/v1/upload", sent.single().path)
        assertEquals(mapOf("fieldtype" to "Attach Image", "accept" to "image/*"), sent.single().parts)
        assertTrue(result.file.path.endsWith("/files/2026/12/fixture.png"))
        assertEquals("fixture.png", result.file.fileName)
        assertEquals("image/png", result.file.mimeType)
        assertEquals(74L, result.file.size)
        assertEquals(listOf(0f, 0.5f, 1f), seen)
    }

    @Test
    fun theEnginesOwnAnswersSortIntoOutcomes() {
        fun body(message: String) = JSONObject("""{"error":{"message":"$message"}}""")
        val wrongType = "Please choose an image file."
        val tooLarge = "That file is too large to upload."
        val cases =
            listOf(
                Triple("wrong type", decodeError(400, body(wrongType)), UploadResult.Rejected(wrongType)),
                Triple("format list", decodeError(415, body("Not that.")), UploadResult.Rejected("Not that.")),
                Triple("too large", decodeError(413, body(tooLarge)), UploadResult.TooLarge(tooLarge)),
                Triple("signed out", decodeError(401, fixture("unauthenticated.json")), UploadResult.Refused(401)),
                Triple("forbidden", decodeError(403, body("no")), UploadResult.Refused(403)),
                Triple("server", decodeError(500, body("boom")), UploadResult.Failed("boom")),
                Triple("offline", KoraError("network_error", "x", retryable = true), UploadResult.Offline),
            )
        for ((name, error, expected) in cases) {
            assertEquals(name, expected, upload(repo(failure = error)))
        }
    }

    @Test
    fun anAnswerWithoutAPathIsAFailureNotACrash() {
        assertTrue(upload(repo(answer = JSONObject())) is UploadResult.Failed)
    }

    @Test
    fun acceptIsOmittedWhenTheFieldHasNone() {
        val sent = mutableListOf<Sent>()
        runBlocking { repo(sent).upload(scope, file, UploadTarget("Attach Image")) }
        assertEquals(mapOf("fieldtype" to "Attach Image"), sent.single().parts)
    }

    @Test
    fun multipartBodyHasItsPartsTheFileAndAKnownLength() {
        val body = MultipartBody(mapOf("fieldtype" to "Attach Image"), file, boundary = "b")
        val out = ByteArrayOutputStream()
        val seen = mutableListOf<Float>()
        body.writeTo(out, seen::add)
        val text = out.toString(Charsets.ISO_8859_1.name())
        assertEquals(body.length, out.size().toLong())
        val first = "--b\r\nContent-Disposition: form-data; name=\"fieldtype\"\r\n\r\nAttach Image\r\n--b\r\n"
        assertTrue(text.startsWith(first))
        assertTrue(text.contains("name=\"file\"; filename=\"fixture.png\"\r\nContent-Type: image/png\r\n\r\n"))
        assertTrue(text.endsWith("\r\n--b--\r\n"))
        assertEquals("multipart/form-data; boundary=b", body.contentType)
        assertEquals(1f, seen.last())
        assertTrue(seen.zipWithNext().all { (a, b) -> a <= b })
    }

    @Test
    fun displayAddressFollowsStudiosAttachmentUrl() {
        val key = "sites/shop/files/2026/12/my photo.png"
        val cases =
            listOf(
                key to "https://example.test/s/shop/api/files/sites/shop/files/2026/12/my%20photo.png",
                "$key?v=2" to "https://example.test/s/shop/api/files/sites/shop/files/2026/12/my%20photo.png?v=2",
                "/api/files/a.png" to "https://example.test/s/shop/api/files/a.png",
                "/uploads/a.png" to "https://example.test/uploads/a.png",
                "https://cdn.test/a.png" to "https://cdn.test/a.png",
                "  " to "",
            )
        for ((stored, expected) in cases) assertEquals(stored, expected, AttachmentAddress.of(scope, stored))
    }
}
