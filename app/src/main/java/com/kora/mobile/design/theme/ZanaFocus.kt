package com.kora.mobile.design.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val InputGlowWidth = 3.dp
private val KeyOutlineWidth = 2.dp
private val KeyOutlineOffset = 2.dp
private const val INPUT_GLOW_ALPHA = 0.25f

/**
 * Focus look of an input (owner ruling): an accent border and a 3 dp accent glow at 25 % behind it.
 * Both follow [radius], the corner radius of the input. Draws nothing when [focused] is false.
 */
@Composable
fun Modifier.zanaInputFocus(
    focused: Boolean,
    radius: Dp = ZanaRadius.md,
): Modifier {
    if (!focused) return this
    val accent = ZanaTheme.colors.accent
    return this
        .drawBehind {
            val glow = InputGlowWidth.toPx()
            val corner = radius.toPx() + glow / 2
            drawRoundRect(
                color = accent.copy(alpha = INPUT_GLOW_ALPHA),
                topLeft = Offset(-glow / 2, -glow / 2),
                size = Size(size.width + glow, size.height + glow),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = glow),
            )
        }.border(width = 1.dp, color = accent, shape = RoundedCornerShape(radius))
}

/**
 * Keyboard focus look of a button: a 2 dp ink outline, 2 dp outside the edge. It shows only when the
 * element has focus and the person is using a keyboard, never for touch or mouse presses.
 */
fun Modifier.zanaKeyFocus(radius: Dp = ZanaRadius.md): Modifier =
    composed {
        var focused by remember { mutableStateOf(false) }
        val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
        onFocusChanged { focused = it.isFocused }.zanaKeyFocusRing(visible = focused && keyboard, radius = radius)
    }

/** Draws the keyboard focus outline when [visible]; [zanaKeyFocus] decides when that is. */
@Composable
fun Modifier.zanaKeyFocusRing(
    visible: Boolean,
    radius: Dp = ZanaRadius.md,
): Modifier {
    if (!visible) return this
    val ink = ZanaTheme.colors.ink
    return this.drawBehind {
        val offset = KeyOutlineOffset.toPx()
        val width = KeyOutlineWidth.toPx()
        val grow = offset + width / 2
        val corner = radius.toPx() + grow
        drawRoundRect(
            color = ink,
            topLeft = Offset(-grow, -grow),
            size = Size(size.width + 2 * grow, size.height + 2 * grow),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = width),
        )
    }
}
