package com.kora.mobile.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.zanaKeyFocus

private val HitSize: Dp = ZanaSize.touch
private val IconSize: Dp = 16.dp
private val DotSize: Dp = 8.dp

/**
 * A square icon-only button. [contentDescription] is required and states the action and any count
 * ("Notifications, 3 unread"). [unread] draws the red dot, never a number.
 */
@Composable
fun ZanaIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    unread: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.md)
    IconButton(
        onClick = onClick,
        modifier =
            modifier
                .size(HitSize)
                .zanaKeyFocus(ZanaRadius.md)
                .clip(shape)
                .semantics { this.contentDescription = contentDescription },
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(contentColor = colors.ink),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(IconSize))
            if (unread) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(DotSize)
                        .clip(CircleShape)
                        .background(colors.red),
                )
            }
        }
    }
}
