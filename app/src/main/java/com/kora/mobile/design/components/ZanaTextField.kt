package com.kora.mobile.design.components

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kora.mobile.R
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.design.theme.zanaInputFocus

/**
 * Single-line text input: label above, a 48 dp field with a lineControl border, then the hint or the
 * error message and an optional character counter. Built on Material 3's outlined field decoration.
 *
 * Focus shows the accent border and glow ([zanaInputFocus]). A non-null [error] turns the border red and
 * shows the message instead of the [hint]; going over [maxLength] does the same border, and the caller
 * supplies the words. The counter turns amber at 90 % of [maxLength] and red above it.
 */
@Composable
fun ZanaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    marker: ZanaFieldMarker = ZanaFieldMarker.None,
    hint: String? = null,
    error: String? = null,
    maxLength: Int? = null,
    placeholder: String? = null,
    prefix: String? = null,
    suffix: String? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyle: TextStyle = ZanaTheme.type.input,
) {
    ZanaFieldFrame(
        spec = FieldSpec(label, marker, hint, error, maxLength, value.length),
        modifier = modifier,
    ) { fieldModifier, isError, interactionSource ->
        ZanaFieldInput(
            value = value,
            onValueChange = onValueChange,
            decoration = FieldDecoration(placeholder, prefix, suffix, trailingIcon),
            mode = FieldMode(singleLine = true, minLines = 1, maxLines = 1, enabled = enabled, readOnly = readOnly),
            isError = isError,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            textStyle = textStyle,
            interactionSource = interactionSource,
            modifier = fieldModifier,
        )
    }
}

/** Whether a field is marked in words. Owner ruling: "(required)" or "(optional)", never an asterisk. */
enum class ZanaFieldMarker(
    @StringRes val text: Int?,
) {
    None(null),
    Required(R.string.field_required),
    Optional(R.string.field_optional),
}

/** Texts and limit of one field; [error] wins over [hint]. [length] is what has been typed. */
internal data class FieldSpec(
    val label: String,
    val marker: ZanaFieldMarker,
    val hint: String?,
    val error: String?,
    val maxLength: Int?,
    val length: Int,
) {
    val level: CounterLevel? get() = maxLength?.let { CounterLevel.of(length, it) }

    /** Red border: the caller sent an error, or the text is over the limit. */
    val isError: Boolean get() = error != null || level == CounterLevel.Over
}

/** What sits inside the border besides the text. */
internal class FieldDecoration(
    val placeholder: String? = null,
    val prefix: String? = null,
    val suffix: String? = null,
    val trailingIcon: (@Composable () -> Unit)? = null,
    val leadingIcon: (@Composable () -> Unit)? = null,
)

/** How the inner field behaves: lines, and whether it can be edited. */
internal class FieldMode(
    val singleLine: Boolean,
    val minLines: Int,
    val maxLines: Int,
    val enabled: Boolean,
    val readOnly: Boolean,
)

/** How full a limited field is. The counter colour follows it. */
internal enum class CounterLevel {
    Normal,
    Near,
    Over,
    ;

    companion object {
        private const val NEAR_PERCENT = 90
        private const val PERCENT = 100

        /** Amber from 90 % of [max], red above it. */
        fun of(
            length: Int,
            max: Int,
        ): CounterLevel =
            when {
                length > max -> Over
                length * PERCENT >= max * NEAR_PERCENT -> Near
                else -> Normal
            }
    }
}

private val FieldShape = RoundedCornerShape(ZanaRadius.md)
private val FieldPadding = PaddingValues(horizontal = ZanaSpace.m, vertical = ZanaSpace.m)

/**
 * Label, field slot and the lines under it. A text field is its own TalkBack node, so the frame gives it
 * the label, marker, hint or error as `Text` (as Material does with its own label and supporting text) and
 * hides the visible copies from TalkBack. The counter is read only when it is near or over the limit.
 */
@Composable
internal fun ZanaFieldFrame(
    spec: FieldSpec,
    modifier: Modifier,
    field: @Composable (Modifier, Boolean, MutableInteractionSource) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val marker = spec.marker.text?.let { stringResource(it) }
    val counter = spec.maxLength?.let { stringResource(R.string.field_counter, spec.length, it) }
    val spoken =
        listOfNotNull(
            listOfNotNull(spec.label, marker).joinToString(" "),
            spec.error ?: spec.hint,
            counter.takeIf { spec.level != CounterLevel.Normal },
        ).map { AnnotatedString(it) }
    val fieldSemantics =
        Modifier.semantics {
            this[SemanticsProperties.Text] = spoken
            spec.error?.let { error(it) }
        }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
        ZanaFieldLabel(text = spec.label, marker = spec.marker, modifier = Modifier.hiddenFromTalkBack())
        Box(Modifier.fillMaxWidth().zanaInputFocus(focused = focused && !spec.isError, radius = ZanaRadius.md)) {
            field(
                Modifier.fillMaxWidth().heightIn(min = ZanaSize.touch).then(fieldSemantics),
                spec.isError,
                interactionSource,
            )
        }
        if (spec.error != null || spec.hint != null || counter != null) FieldFooter(spec, counter)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.hiddenFromTalkBack(): Modifier = semantics { invisibleToUser() }

@Composable
private fun FieldFooter(
    spec: FieldSpec,
    counter: String?,
) {
    val colors = ZanaTheme.colors
    Row(
        modifier = Modifier.hiddenFromTalkBack(),
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        Box(Modifier.weight(1f)) {
            when {
                spec.error != null -> Text(spec.error, style = ZanaTheme.type.smallStrong, color = colors.red)
                spec.hint != null -> Text(spec.hint, style = ZanaTheme.type.small, color = colors.ink3)
            }
        }
        if (counter != null) {
            val tone =
                when (spec.level) {
                    CounterLevel.Near -> colors.amberInk
                    CounterLevel.Over -> colors.red
                    else -> colors.ink3
                }
            Text(text = counter, style = ZanaTheme.type.small.tabular(), color = tone)
        }
    }
}

/**
 * When true the text cursor is not drawn. The cursor blinks, so a screenshot taken on either half of the
 * blink differs; the focus screenshot test sets this to keep the golden stable.
 */
internal val LocalHiddenCaret = staticCompositionLocalOf { false }

/** The editable box: a [BasicTextField] drawn with Material 3's outlined decoration, 48 dp minimum. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ZanaFieldInput(
    value: String,
    onValueChange: (String) -> Unit,
    decoration: FieldDecoration,
    mode: FieldMode,
    isError: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    visualTransformation: VisualTransformation,
    textStyle: TextStyle,
    interactionSource: MutableInteractionSource,
    modifier: Modifier,
) {
    val colors = ZanaTheme.colors
    val fieldColors = zanaFieldColors()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = mode.enabled,
        readOnly = mode.readOnly,
        textStyle = textStyle.copy(color = if (mode.enabled) colors.ink else colors.ink3),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = mode.singleLine,
        minLines = mode.minLines,
        maxLines = mode.maxLines,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(if (LocalHiddenCaret.current) Color.Transparent else colors.accent),
    ) { innerTextField ->
        OutlinedTextFieldDefaults.DecorationBox(
            value = value,
            innerTextField = innerTextField,
            enabled = mode.enabled,
            singleLine = mode.singleLine,
            visualTransformation = visualTransformation,
            interactionSource = interactionSource,
            isError = isError,
            placeholder = decoration.placeholder?.let { { Text(it, style = textStyle) } },
            prefix = decoration.prefix?.let { { Text(it, style = textStyle) } },
            suffix = decoration.suffix?.let { { Text(it, style = textStyle) } },
            leadingIcon = decoration.leadingIcon,
            trailingIcon = decoration.trailingIcon,
            colors = fieldColors,
            contentPadding = FieldPadding,
            container = {
                OutlinedTextFieldDefaults.Container(
                    enabled = mode.enabled,
                    isError = isError,
                    interactionSource = interactionSource,
                    colors = fieldColors,
                    shape = FieldShape,
                    focusedBorderThickness = 1.dp,
                    unfocusedBorderThickness = 1.dp,
                )
            },
        )
    }
}

/**
 * Field colours from the tokens. The focused border is transparent because [zanaInputFocus] draws the
 * accent border and glow around the field.
 */
@Composable
internal fun zanaFieldColors() =
    ZanaTheme.colors.let { c ->
        OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.ink,
            unfocusedTextColor = c.ink,
            disabledTextColor = c.ink3,
            errorTextColor = c.ink,
            focusedContainerColor = c.paper,
            unfocusedContainerColor = c.paper,
            disabledContainerColor = c.surface2,
            errorContainerColor = c.paper,
            cursorColor = c.accent,
            errorCursorColor = c.red,
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = c.lineControl,
            disabledBorderColor = c.line2,
            errorBorderColor = c.red,
            focusedPlaceholderColor = c.ink3,
            unfocusedPlaceholderColor = c.ink3,
            disabledPlaceholderColor = c.ink3,
            errorPlaceholderColor = c.ink3,
            focusedPrefixColor = c.ink3,
            unfocusedPrefixColor = c.ink3,
            disabledPrefixColor = c.ink3,
            errorPrefixColor = c.ink3,
            focusedSuffixColor = c.ink3,
            unfocusedSuffixColor = c.ink3,
            disabledSuffixColor = c.ink3,
            errorSuffixColor = c.ink3,
            focusedTrailingIconColor = c.ink3,
            unfocusedTrailingIconColor = c.ink3,
            disabledTrailingIconColor = c.ink3,
            errorTrailingIconColor = c.red,
        )
    }

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ZanaTextFieldPreview() {
    ZanaTheme(dark = isSystemInDarkTheme()) {
        Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) {
            ZanaTextField("Mama Njeri Duka", {}, "Business name", hint = "On receipts and the website")
            ZanaTextField(
                "20,0o0",
                {},
                "Credit limit",
                marker = ZanaFieldMarker.Required,
                error = "Enter an amount, like 20,000.",
            )
            ZanaTextField("Mama", {}, "Short name", maxLength = 70)
        }
    }
}
