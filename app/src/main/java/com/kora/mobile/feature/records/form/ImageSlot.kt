package com.kora.mobile.feature.records.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.ColorPainter
import com.kora.mobile.core.network.UploadFile
import com.kora.mobile.data.records.UploadRepository
import com.kora.mobile.data.records.UploadResult
import com.kora.mobile.data.records.UploadTarget
import com.kora.mobile.design.components.ZanaImageField
import com.kora.mobile.design.components.ZanaImageState
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.launch

/** Where one image field is in sending a photo; the stored path itself lives in the form's value. */
private sealed interface Sending {
    data object Idle : Sending

    data class Busy(
        val progress: Float,
    ) : Sending

    data class Broke(
        val message: String,
    ) : Sending
}

/**
 * The form's slot for an Attach Image field: [ZanaImageField] with the photo picker and camera, sending the photo
 * through [uploads] and storing the returned path as the field's value. Nothing is sent while [online] is false.
 * The stored photo is not fetched back (it needs the signed-in image request), so a stored one shows its file name.
 */
@Composable
internal fun ImageSlot(
    args: FieldSlotArgs,
    scope: Scope,
    uploads: UploadRepository,
    online: Boolean,
    modifier: Modifier = Modifier,
) {
    val texts = imageFieldTexts()
    val coroutines = rememberCoroutineScope()
    var sending by remember { mutableStateOf<Sending>(Sending.Idle) }
    var lastFile by remember { mutableStateOf<UploadFile?>(null) }
    val latestChange by rememberUpdatedState(args.onChange)
    val field = args.field
    val send: (UploadFile) -> Unit = { file ->
        lastFile = file
        sending = Sending.Busy(0f)
        coroutines.launch {
            val target = UploadTarget(field.fieldtype, field.accept)
            val result = uploads.upload(scope, file, target) { sending = Sending.Busy(it) }
            if (result is UploadResult.Stored) {
                latestChange(result.file.path)
                sending = Sending.Idle
            } else {
                sending = Sending.Broke(brokenText(result, texts.offlineMessage, texts.failedTitle))
            }
        }
    }
    val pick =
        rememberImagePick { file ->
            if (file != null) send(file) else sending = Sending.Broke(texts.failedTitle)
        }
    val stored = (args.value as? String)?.takeIf { it.isNotBlank() }
    val placeholder = ColorPainter(ZanaTheme.colors.surface2)
    val state =
        when (val now = sending) {
            is Sending.Busy -> ZanaImageState.Uploading(now.progress)
            is Sending.Broke -> ZanaImageState.Failed(now.message)
            Sending.Idle ->
                when {
                    stored != null -> ZanaImageState.Done(placeholder, stored.substringAfterLast('/'))
                    !online -> ZanaImageState.Offline
                    else -> ZanaImageState.Empty
                }
        }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
        ZanaImageField(
            state = state,
            label = field.label,
            texts = texts,
            onPick = pick.pick,
            onTakePhoto = pick.takePhoto,
            onRemove = { latestChange(null) },
            onRetry = { lastFile?.let(send) ?: pick.pick() },
            required = args.look.required,
            hint = args.look.hint,
            enabled = args.look.enabled,
        )
        args.look.problem?.let { Text(it, style = ZanaTheme.type.small, color = ZanaTheme.colors.redInk) }
    }
}

private fun brokenText(
    result: UploadResult,
    offline: String,
    fallback: String,
): String =
    when (result) {
        UploadResult.Offline -> offline
        is UploadResult.TooLarge -> result.message
        is UploadResult.Rejected -> result.message
        is UploadResult.Failed -> result.message.ifBlank { fallback }
        is UploadResult.Refused, is UploadResult.Stored -> fallback
    }
