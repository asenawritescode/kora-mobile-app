// The file is named for the composable it holds; the state and texts are its only other types.
@file:Suppress("MatchingDeclarationName")

package com.kora.mobile.design.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** What an image field shows. The image is a [Painter] the caller loads, so `design/` never touches the network. */
sealed interface ZanaImageState {
    /** No photo yet: the drop zone with its two ways to add one. */
    data object Empty : ZanaImageState

    /** [progress] is 0 to 1. [preview] is the chosen photo when it is already on the phone. */
    data class Uploading(
        val progress: Float,
        val preview: Painter? = null,
    ) : ZanaImageState

    /** The photo is stored; [fileName] is shown under it when known. */
    data class Done(
        val image: Painter,
        val fileName: String? = null,
    ) : ZanaImageState

    /** The photo was refused or the send broke; [message] says why in plain words. */
    data class Failed(
        val message: String,
    ) : ZanaImageState

    /** There is no connection: nothing can be sent until it is back. */
    data object Offline : ZanaImageState
}

/** The words of an image field; the caller supplies them, the design layer reads no resources for them. */
data class ZanaImageTexts(
    val choose: String,
    val takePhoto: String,
    val replace: String,
    val remove: String,
    val retry: String,
    val uploading: String,
    val failedTitle: String,
    val offlineTitle: String,
    val offlineMessage: String,
    val imageDescription: String,
)

private const val PREVIEW_RATIO = 2f
private const val UPLOADING_PERCENT = 100

/**
 * The Attach Image control: label with its "(required)" or "(optional)" marker, an optional [hint] (accepted types,
 * size), then the state's box. [onPick] opens the photo picker, [onTakePhoto] the camera, [onRemove] clears a stored
 * photo, [onRetry] sends a failed one again. In [ZanaImageState.Offline] both ways to add a photo are off.
 */
@Composable
fun ZanaImageField(
    state: ZanaImageState,
    label: String,
    texts: ZanaImageTexts,
    onPick: () -> Unit,
    onTakePhoto: () -> Unit,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    required: Boolean = false,
    hint: String? = null,
    enabled: Boolean = true,
) {
    val marker = if (required) ZanaFieldMarker.Required else ZanaFieldMarker.Optional
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
        ZanaFieldLabel(text = label, marker = marker)
        if (hint != null) Text(hint, style = ZanaTheme.type.small, color = ZanaTheme.colors.ink3)
        when (state) {
            ZanaImageState.Empty -> DropZone(texts, enabled, onPick, onTakePhoto)
            ZanaImageState.Offline -> {
                ZanaAlert(
                    title = texts.offlineTitle,
                    message = texts.offlineMessage,
                    tone = ZanaAlertTone.Warning,
                )
                DropZone(texts, enabled = false, onPick, onTakePhoto)
            }
            is ZanaImageState.Uploading -> UploadingBox(state, texts)
            is ZanaImageState.Done -> DoneBox(state, texts, enabled, onPick, onRemove)
            is ZanaImageState.Failed -> FailedBox(state, texts, enabled, onRetry, onPick)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DropZone(
    texts: ZanaImageTexts,
    enabled: Boolean,
    onPick: () -> Unit,
    onTakePhoto: () -> Unit,
) {
    val colors = ZanaTheme.colors
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .dashedBorder(colors.lineStrong, ZanaRadius.lg)
                .padding(ZanaSpace.l),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Icon(
            imageVector = Icons.Outlined.Image,
            contentDescription = null,
            tint = colors.ink2,
            modifier = Modifier.size(ZanaSpace.xl),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
        ) {
            ZanaButton(
                label = texts.choose,
                onClick = onPick,
                variant = ZanaButtonVariant.Secondary,
                enabled = enabled,
            )
            ZanaButton(
                label = texts.takePhoto,
                onClick = onTakePhoto,
                variant = ZanaButtonVariant.Secondary,
                icon = Icons.Outlined.PhotoCamera,
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun UploadingBox(
    state: ZanaImageState.Uploading,
    texts: ZanaImageTexts,
) {
    val percent = (state.progress.coerceIn(0f, 1f) * UPLOADING_PERCENT).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        Preview(state.preview, texts.imageDescription)
        ZanaProgress(progress = state.progress, label = texts.uploading)
        Text(
            text = "${texts.uploading} $percent%",
            style = ZanaTheme.type.small,
            color = ZanaTheme.colors.ink2,
        )
    }
}

@Composable
private fun DoneBox(
    state: ZanaImageState.Done,
    texts: ZanaImageTexts,
    enabled: Boolean,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        Preview(state.image, texts.imageDescription)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
            Text(
                text = state.fileName.orEmpty(),
                style = ZanaTheme.type.small,
                color = ZanaTheme.colors.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            ZanaButton(texts.replace, onReplace, variant = ZanaButtonVariant.Secondary, enabled = enabled)
            ZanaButton(texts.remove, onRemove, variant = ZanaButtonVariant.DangerQuiet, enabled = enabled)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FailedBox(
    state: ZanaImageState.Failed,
    texts: ZanaImageTexts,
    enabled: Boolean,
    onRetry: () -> Unit,
    onPick: () -> Unit,
) {
    val colors = ZanaTheme.colors
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.redTint, RoundedCornerShape(ZanaRadius.lg))
                .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Text(texts.failedTitle, style = ZanaTheme.type.smallBold, color = colors.redInk)
        Text(state.message, style = ZanaTheme.type.small, color = colors.redInk)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
        ) {
            ZanaButton(texts.retry, onRetry, variant = ZanaButtonVariant.Secondary, enabled = enabled)
            ZanaButton(texts.choose, onPick, variant = ZanaButtonVariant.Quiet, enabled = enabled)
        }
    }
}

/** The photo (or a grey block while it is still the only thing known) at the board's 2:1 shape. */
@Composable
private fun Preview(
    image: Painter?,
    description: String,
) {
    val frame =
        Modifier
            .fillMaxWidth()
            .aspectRatio(PREVIEW_RATIO)
            .clip(RoundedCornerShape(ZanaRadius.lg))
    if (image == null) {
        Box(frame.background(ZanaTheme.colors.skeleton))
    } else {
        Image(
            painter = image,
            contentDescription = description,
            contentScale = ContentScale.Crop,
            modifier = frame,
        )
    }
}

private fun Modifier.dashedBorder(
    color: Color,
    radius: Dp,
): Modifier =
    drawBehind {
        val dash = ZanaSpace.s.toPx()
        drawRoundRect(
            color = color,
            cornerRadius = CornerRadius(radius.toPx()),
            style =
                Stroke(
                    width = ZanaBorder.selected.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash / 2)),
                ),
        )
    }
