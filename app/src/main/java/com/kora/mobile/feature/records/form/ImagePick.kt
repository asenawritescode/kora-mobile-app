package com.kora.mobile.feature.records.form

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.kora.mobile.core.network.UploadFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** The two ways to add a photo, for the image field's `onPick` and `onTakePhoto`. */
class ImagePick internal constructor(
    val pick: () -> Unit,
    val takePhoto: () -> Unit,
)

private const val PHOTO_DIR = "photos"

/**
 * The system photo picker and the camera as two launchers. A chosen or taken photo is read, turned upright and
 * shrunk to [PhotoScale.LONGEST_SIDE] off the main thread, then handed to [onPhoto] as an [UploadFile]; null means
 * the file could not be read as an image. Cancelling either screen calls nothing. The camera writes to a private
 * cache file that is deleted after it is read.
 */
@Composable
fun rememberImagePick(onPhoto: (UploadFile?) -> Unit): ImagePick {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onPhoto)
    var pendingShot by rememberSaveable { mutableStateOf<String?>(null) }

    fun read(
        uri: Uri,
        afterwards: () -> Unit = {},
    ) {
        scope.launch {
            val photo = withContext(Dispatchers.IO) { readPhoto(context.contentResolver, uri).also { afterwards() } }
            latest(photo)
        }
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) read(uri)
        }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
            val file = pendingShot?.let(::File)
            pendingShot = null
            if (taken && file != null) read(photoUri(context, file)) { file.delete() } else file?.delete()
        }
    return remember(picker, camera) {
        ImagePick(
            pick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            takePhoto = {
                val dir = File(context.cacheDir, PHOTO_DIR).apply { mkdirs() }
                val file = File(dir, UUID.randomUUID().toString() + ".jpg")
                pendingShot = file.absolutePath
                camera.launch(photoUri(context, file))
            },
        )
    }
}

private fun photoUri(
    context: Context,
    file: File,
): Uri = FileProvider.getUriForFile(context, context.packageName + ".photos", file)
