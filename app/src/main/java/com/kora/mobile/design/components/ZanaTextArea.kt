package com.kora.mobile.design.components

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/**
 * Multi-line text input for notes, messages and reasons. Same look, focus, error and counter as
 * [ZanaTextField]; it grows with its text from [minLines] up to [maxLines]. [onSubmit], when set, runs on
 * Ctrl + Enter from a hardware keyboard (where a Save button sits next to the area).
 */
@Composable
fun ZanaTextArea(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    marker: ZanaFieldMarker = ZanaFieldMarker.None,
    hint: String? = null,
    error: String? = null,
    maxLength: Int? = null,
    placeholder: String? = null,
    minLines: Int = DEFAULT_MIN_LINES,
    maxLines: Int = Int.MAX_VALUE,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onSubmit: (() -> Unit)? = null,
) {
    ZanaFieldFrame(
        spec = FieldSpec(label, marker, hint, error, maxLength, value.length),
        modifier = modifier,
    ) { fieldModifier, isError, interactionSource ->
        ZanaFieldInput(
            value = value,
            onValueChange = onValueChange,
            decoration = FieldDecoration(placeholder = placeholder),
            mode =
                FieldMode(
                    singleLine = false,
                    minLines = minLines,
                    maxLines = maxLines,
                    enabled = enabled,
                    readOnly = readOnly,
                ),
            isError = isError,
            keyboardOptions = keyboardOptions,
            keyboardActions = KeyboardActions.Default,
            visualTransformation = VisualTransformation.None,
            textStyle = ZanaTheme.type.input,
            interactionSource = interactionSource,
            modifier = fieldModifier.submitOnCtrlEnter(onSubmit),
        )
    }
}

private const val DEFAULT_MIN_LINES = 3

private fun Modifier.submitOnCtrlEnter(onSubmit: (() -> Unit)?): Modifier =
    if (onSubmit == null) {
        this
    } else {
        onPreviewKeyEvent { event ->
            val hit = event.type == KeyEventType.KeyDown && event.isCtrlPressed && event.key == Key.Enter
            if (hit) onSubmit()
            hit
        }
    }

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ZanaTextAreaPreview() {
    ZanaTheme(dark = isSystemInDarkTheme()) {
        ZanaTextArea("Deliver after 5 pm.", {}, "Note", Modifier.padding(ZanaSpace.l), maxLength = 200)
    }
}
