package com.kora.mobile.data.records

import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.network.UploadFile
import com.kora.mobile.core.network.engineAddress
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.net.URLEncoder

/** A stored attachment: [path] is what the field keeps, the rest is for showing it. */
data class StoredFile(
    val path: String,
    val fileName: String,
    val mimeType: String,
    val size: Long,
)

/** The outcome of one upload. Nothing here throws for an Engine or network answer. */
sealed interface UploadResult {
    data class Stored(
        val file: StoredFile,
    ) : UploadResult

    /** The Engine could not be reached. */
    data object Offline : UploadResult

    /** 413: the Engine's limit, in the Engine's words. */
    data class TooLarge(
        val message: String,
    ) : UploadResult

    /** 400, 415 or 422: the Engine does not take this kind of file, in the Engine's words. */
    data class Rejected(
        val message: String,
    ) : UploadResult

    /** 401 or 403: the person may not upload (or is signed out). */
    data class Refused(
        val status: Int,
    ) : UploadResult

    data class Failed(
        val message: String,
    ) : UploadResult
}

/** The multipart POST the upload needs; [KoraHttpClient.upload] fits through [EngineUploadRepository]. */
fun interface UploadTransport {
    suspend fun upload(
        scope: Scope,
        path: String,
        parts: Map<String, String>,
        file: UploadFile,
        onProgress: (Float) -> Unit,
    ): Any
}

/** [UploadTransport] over [KoraHttpClient]. */
private class KoraHttpUpload(
    private val http: KoraHttpClient,
) : UploadTransport {
    override suspend fun upload(
        scope: Scope,
        path: String,
        parts: Map<String, String>,
        file: UploadFile,
        onProgress: (Float) -> Unit,
    ) = http.upload(scope, path, parts, file, onProgress)
}

/** What the upload call needs besides the file: the field's `fieldtype` and its optional `accept` list. */
data class UploadTarget(
    val fieldtype: String,
    val accept: String? = null,
)

/** Sends a file to the Engine's `/api/v1/upload`. The Engine, not the app, decides type and size limits. */
interface UploadRepository {
    suspend fun upload(
        scope: Scope,
        file: UploadFile,
        target: UploadTarget,
        onProgress: (Float) -> Unit = {},
    ): UploadResult
}

class EngineUploadRepository(
    private val transport: UploadTransport,
) : UploadRepository {
    constructor(http: KoraHttpClient) : this(KoraHttpUpload(http))

    @Suppress("TooGenericExceptionCaught")
    override suspend fun upload(
        scope: Scope,
        file: UploadFile,
        target: UploadTarget,
        onProgress: (Float) -> Unit,
    ): UploadResult {
        val parts =
            buildMap {
                put(FIELDTYPE, target.fieldtype)
                target.accept?.takeIf(String::isNotBlank)?.let { put(ACCEPT, it) }
            }
        return try {
            stored(transport.upload(scope, UPLOAD_PATH, parts, file, onProgress))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: KoraError) {
            error.toResult()
        }
    }

    private fun stored(answer: Any): UploadResult {
        val data = answer as? JSONObject
        val path = data?.optString("path").orEmpty()
        if (data == null || path.isBlank()) return UploadResult.Failed("The Engine did not say where the file went.")
        return UploadResult.Stored(
            StoredFile(
                path = path,
                fileName = data.optString("filename").ifBlank { path.substringAfterLast('/') },
                mimeType = data.optString("mime_type"),
                size = data.optLong("size"),
            ),
        )
    }

    private fun KoraError.toResult(): UploadResult =
        when {
            code == "network_error" || (retryable && status == null) -> UploadResult.Offline
            status in REFUSED -> UploadResult.Refused(checkNotNull(status))
            status == TOO_LARGE -> UploadResult.TooLarge(message)
            status in REJECTED -> UploadResult.Rejected(message)
            else -> UploadResult.Failed(message)
        }

    private companion object {
        const val UPLOAD_PATH = "/api/v1/upload"
        const val FIELDTYPE = "fieldtype"
        const val ACCEPT = "accept"
        const val TOO_LARGE = 413
        val REFUSED = setOf(401, 403)
        val REJECTED = setOf(400, 415, 422)
    }
}

/**
 * Where to read a stored attachment value, as Studio's `attachmentUrl` does: a full address or a rooted path outside
 * the API is used as it is, a rooted `/api/` path and a bare stored key both go through `/api/files/` on the
 * workspace's address (with the `/s/<site>` prefix once), and a `?` or `#` suffix is kept.
 */
object AttachmentAddress {
    private val absolute = Regex("^([a-z][a-z0-9+.-]*:|//)", RegexOption.IGNORE_CASE)

    fun of(
        scope: Scope,
        value: String,
    ): String {
        val stored = value.trim()
        if (stored.isEmpty() || absolute.containsMatchIn(stored)) return stored
        val suffixAt = stored.indexOfFirst { it == '?' || it == '#' }
        val body = if (suffixAt < 0) stored else stored.substring(0, suffixAt)
        val suffix = if (suffixAt < 0) "" else stored.substring(suffixAt)
        val path =
            when {
                body.startsWith("/api/") -> body
                body.startsWith("/") -> return scope.origin.trimEnd('/') + stored
                else -> "/api/files/" + body.split('/').joinToString("/") { encode(it) }
            }
        return engineAddress(scope, path, emptyMap()).url.toString() + suffix
    }

    private fun encode(segment: String) = URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
}
