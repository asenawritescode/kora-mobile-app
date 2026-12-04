package com.kora.mobile.core.network

import java.io.OutputStream
import java.util.UUID

/** The one file of an upload: its [name], its [mimeType] and its [bytes] (already scaled down when it is a photo). */
class UploadFile(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray,
)

/** A `multipart/form-data` body of text [parts] and one [file], with a known length so it can be streamed. */
internal class MultipartBody(
    parts: Map<String, String>,
    private val file: UploadFile,
    boundary: String = "kora-" + UUID.randomUUID().toString().replace("-", ""),
) {
    val contentType = "multipart/form-data; boundary=$boundary"
    private val head: ByteArray
    private val tail = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)

    init {
        val text = StringBuilder()
        for ((name, value) in parts) {
            text.append("--$boundary\r\n")
            text.append("Content-Disposition: form-data; name=\"${quoted(name)}\"\r\n\r\n")
            text.append(value).append("\r\n")
        }
        text.append("--$boundary\r\n")
        text.append("Content-Disposition: form-data; name=\"file\"; filename=\"${quoted(file.name)}\"\r\n")
        text.append("Content-Type: ${file.mimeType.ifBlank { "application/octet-stream" }}\r\n\r\n")
        head = text.toString().toByteArray(Charsets.UTF_8)
    }

    val length: Long get() = head.size.toLong() + file.bytes.size + tail.size

    /** Writes the body; [onProgress] gets the fraction of the file's bytes written, 0 to 1, ending at 1. */
    fun writeTo(
        out: OutputStream,
        onProgress: (Float) -> Unit,
    ) {
        out.write(head)
        var written = 0
        val total = file.bytes.size
        onProgress(0f)
        while (written < total) {
            val count = minOf(CHUNK, total - written)
            out.write(file.bytes, written, count)
            written += count
            onProgress(written.toFloat() / total)
        }
        out.write(tail)
        out.flush()
    }

    private fun quoted(value: String) = value.replace("\"", "'").replace("\r", " ").replace("\n", " ")

    private companion object {
        const val CHUNK = 8 * 1024
    }
}
