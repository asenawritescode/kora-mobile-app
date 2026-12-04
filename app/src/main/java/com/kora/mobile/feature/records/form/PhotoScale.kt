package com.kora.mobile.feature.records.form

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import com.kora.mobile.core.network.UploadFile
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** The pixel size a photo is sent at: nothing longer than [LONGEST_SIDE] on its longest side. */
object PhotoScale {
    const val LONGEST_SIDE = 2048
    const val JPEG_QUALITY = 85

    /** [width] x [height] shrunk to fit [LONGEST_SIDE], keeping the shape; unchanged when it already fits. */
    fun targetSize(
        width: Int,
        height: Int,
    ): Pair<Int, Int> {
        val longest = maxOf(width, height)
        if (longest <= LONGEST_SIDE) return width to height
        val ratio = LONGEST_SIDE.toDouble() / longest
        return maxOf(1, Math.round(width * ratio).toInt()) to maxOf(1, Math.round(height * ratio).toInt())
    }

    /** The largest power-of-two decode step that still leaves the photo at least as big as [targetSize]. */
    fun sampleSize(
        width: Int,
        height: Int,
    ): Int {
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= LONGEST_SIDE) sample *= 2
        return sample
    }

    /** Clockwise degrees an EXIF orientation asks for (0 for normal, unknown or mirrored ones). */
    fun degrees(orientation: Int): Int = quarterTurns[orientation] ?: 0

    private val quarterTurns =
        mapOf(
            ExifInterface.ORIENTATION_ROTATE_90 to 90,
            ExifInterface.ORIENTATION_ROTATE_180 to 180,
            ExifInterface.ORIENTATION_ROTATE_270 to 270,
        )
}

/**
 * Reads the picked photo for upload: untouched when it already fits and needs no turning, otherwise decoded,
 * turned upright, shrunk to [PhotoScale.LONGEST_SIDE] and saved as JPEG. Null when the file is not a readable image.
 * Call off the main thread.
 */
internal fun readPhoto(
    resolver: ContentResolver,
    uri: Uri,
): UploadFile? =
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val turn = resolver.openInputStream(uri)?.use { PhotoScale.degrees(orientationOf(it)) } ?: 0
        val name = displayName(resolver, uri)
        when {
            bounds.outWidth <= 0 || bounds.outHeight <= 0 -> null
            turn == 0 && maxOf(bounds.outWidth, bounds.outHeight) <= PhotoScale.LONGEST_SIDE ->
                resolver.openInputStream(uri)?.use { UploadFile(name, bounds.outMimeType.orEmpty(), it.readBytes()) }
            else -> scaledJpeg(resolver, uri, bounds, turn, name)
        }
    } catch (_: IOException) {
        null
    }

private fun orientationOf(stream: InputStream): Int =
    ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)

private fun scaledJpeg(
    resolver: ContentResolver,
    uri: Uri,
    bounds: BitmapFactory.Options,
    turn: Int,
    name: String,
): UploadFile? {
    val sample = PhotoScale.sampleSize(bounds.outWidth, bounds.outHeight)
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    val (width, _) = PhotoScale.targetSize(bounds.outWidth, bounds.outHeight)
    val scale = minOf(1f, width.toFloat() / decoded.width)
    val matrix = Matrix().apply { postScale(scale, scale) }
    matrix.postRotate(turn.toFloat())
    val upright = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    val out = ByteArrayOutputStream()
    upright.compress(Bitmap.CompressFormat.JPEG, PhotoScale.JPEG_QUALITY, out)
    return UploadFile(name.substringBeforeLast('.', name) + ".jpg", "image/jpeg", out.toByteArray())
}

private fun displayName(
    resolver: ContentResolver,
    uri: Uri,
): String {
    val found =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    return found?.takeIf(String::isNotBlank) ?: "photo.jpg"
}
