package com.kora.mobile.design.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.theme.ZanaColors
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.zanaKeyFocus

/**
 * When true the busy spinner is drawn as a fixed three-quarter arc instead of spinning. Screenshot and
 * semantics tests set it: an endless animation keeps a Robolectric Compose test from going idle.
 */
internal val LocalStaticSpinner = staticCompositionLocalOf { false }

/** Looks of [ZanaButton]. Use one [Primary] per view; [Danger] only as the confirm of an irreversible action. */
enum class ZanaButtonVariant {
    /** Action fill, paper text: the one thing most people came to do. */
    Primary,

    /** Paper fill, line border: the other actions next to the primary. */
    Secondary,

    /** No fill, no border: low-stakes actions in toolbars and lists. */
    Quiet,

    /** Paper fill, line border, red text: starts something destructive. */
    DangerQuiet,

    /** Red fill, paper text: the final confirm inside a confirm dialog. */
    Danger,
}

/** Sizes, colours and borders of [ZanaButton], read from the Zana tokens. */
object ZanaButtonDefaults {
    /** Corner radius of every button. */
    val Radius: Dp = ZanaRadius.md

    /** Leading icon and busy spinner size. */
    val IconSize: Dp = ZanaSize.iconButton

    /** Smallest button height; a full-width main action is the same 48 dp. */
    val MinHeight: Dp = ZanaSize.mainAction

    private val SpinnerStroke = 2.dp
    private val ContentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

    /** Horizontal and vertical padding inside a button. */
    fun contentPadding(): PaddingValues = ContentPadding

    /** Colours of [variant]; [busy] swaps a filled button to the `actionBusy` fill. */
    fun colors(
        variant: ZanaButtonVariant,
        c: ZanaColors,
        busy: Boolean = false,
    ): ButtonColors {
        val container =
            when (variant) {
                ZanaButtonVariant.Primary -> if (busy) c.actionBusy else c.action
                ZanaButtonVariant.Danger -> c.red
                ZanaButtonVariant.Secondary, ZanaButtonVariant.DangerQuiet -> c.paper
                ZanaButtonVariant.Quiet -> Color.Transparent
            }
        val content =
            when (variant) {
                ZanaButtonVariant.Primary, ZanaButtonVariant.Danger -> c.paper
                ZanaButtonVariant.Secondary, ZanaButtonVariant.Quiet -> c.ink
                ZanaButtonVariant.DangerQuiet -> c.red
            }
        return ButtonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = container.copy(alpha = DISABLED_ALPHA),
            disabledContentColor = content.copy(alpha = DISABLED_ALPHA),
        )
    }

    /** The `line2` border of the paper variants; null for the filled and quiet ones. */
    fun border(
        variant: ZanaButtonVariant,
        c: ZanaColors,
    ): BorderStroke? =
        when (variant) {
            ZanaButtonVariant.Secondary, ZanaButtonVariant.DangerQuiet -> BorderStroke(1.dp, c.line2)
            else -> null
        }

    internal fun spinnerStroke(): Dp = SpinnerStroke

    private const val DISABLED_ALPHA = 0.5f
}

/**
 * The Zana button. [label] is the verb ("Save changes"); while [busy] the button shows [busyLabel]
 * ("Saving...") and a spinner in place of [icon], keeps its width, and ignores presses. A busy or
 * refused action stays enabled for TalkBack; pass [enabled] false only when the action truly cannot apply.
 * [pill] makes the ends fully round, as the sheet's sticky action is drawn in DS-Native.
 */
@Composable
fun ZanaButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ZanaButtonVariant = ZanaButtonVariant.Primary,
    icon: ImageVector? = null,
    busy: Boolean = false,
    busyLabel: String = label,
    fullWidth: Boolean = false,
    enabled: Boolean = true,
    pill: Boolean = false,
) {
    val colors = ZanaTheme.colors
    val radius = if (pill) ZanaRadius.pill else ZanaButtonDefaults.Radius
    val shape = RoundedCornerShape(radius)
    val buttonModifier =
        modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .zanaKeyFocus(radius)
            .heightIn(min = ZanaButtonDefaults.MinHeight)
            .semantics { if (busy) stateDescription = busyLabel }
    val buttonColors = ZanaButtonDefaults.colors(variant, colors, busy)
    val border = ZanaButtonDefaults.border(variant, colors)
    val press = if (busy) ({}) else onClick
    val content: @Composable RowScope.() -> Unit = {
        ButtonContent(label = label, busyLabel = busyLabel, icon = icon, busy = busy)
    }
    val padding = ZanaButtonDefaults.contentPadding()
    val elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
    when (variant) {
        ZanaButtonVariant.Primary, ZanaButtonVariant.Danger ->
            Button(
                onClick = press,
                modifier = buttonModifier,
                enabled = enabled,
                shape = shape,
                colors = buttonColors,
                elevation = elevation,
                contentPadding = padding,
                content = content,
            )
        ZanaButtonVariant.Secondary, ZanaButtonVariant.DangerQuiet ->
            OutlinedButton(
                onClick = press,
                modifier = buttonModifier,
                enabled = enabled,
                shape = shape,
                colors = buttonColors,
                elevation = elevation,
                border = border,
                contentPadding = padding,
                content = content,
            )
        ZanaButtonVariant.Quiet ->
            TextButton(
                onClick = press,
                modifier = buttonModifier,
                enabled = enabled,
                shape = shape,
                colors = buttonColors,
                elevation = elevation,
                contentPadding = padding,
                content = content,
            )
    }
}

/**
 * Idle and busy content share one box so the button keeps its width: the longer of the two sets the size
 * and only the current one is drawn and read by TalkBack.
 */
@Composable
private fun ButtonContent(
    label: String,
    busyLabel: String,
    icon: ImageVector?,
    busy: Boolean,
) {
    val iconSize = Modifier.size(ZanaButtonDefaults.IconSize)
    Box(contentAlignment = Alignment.Center) {
        ButtonRow(label, Modifier.alpha(if (busy) 0f else 1f).hide(busy)) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = iconSize)
        }
        ButtonRow(busyLabel, Modifier.alpha(if (busy) 1f else 0f).hide(!busy)) {
            if (busy) ButtonSpinner() else Spacer(iconSize)
        }
    }
}

private fun Modifier.hide(hidden: Boolean): Modifier = if (hidden) clearAndSetSemantics { } else this

@Composable
private fun ButtonRow(
    text: String,
    modifier: Modifier,
    lead: @Composable () -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        lead()
        Text(text, style = ZanaTheme.type.button)
    }
}

@Composable
private fun ButtonSpinner() {
    val modifier = Modifier.size(ZanaButtonDefaults.IconSize)
    val color = LocalContentColor.current
    val stroke = ZanaButtonDefaults.spinnerStroke()
    if (LocalStaticSpinner.current) {
        CircularProgressIndicator(
            progress = { STATIC_PROGRESS },
            modifier = modifier,
            color = color,
            strokeWidth = stroke,
        )
    } else {
        CircularProgressIndicator(modifier = modifier, color = color, strokeWidth = stroke)
    }
}

private const val STATIC_PROGRESS = 0.75f
