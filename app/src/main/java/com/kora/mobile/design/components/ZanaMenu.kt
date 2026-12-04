package com.kora.mobile.design.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.theme.ZanaShapes
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** What a [ZanaMenu] lists: rows ([ZanaMenuItem]) and separators ([ZanaMenuDivider]). */
sealed interface ZanaMenuEntry

/** A line between groups of rows, so a destructive row sits apart from the rest. */
object ZanaMenuDivider : ZanaMenuEntry

/** One row of a [ZanaMenu]. [destructive] makes it red (sign out, delete). */
data class ZanaMenuItem(
    val label: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
) : ZanaMenuEntry

/**
 * Small panel anchored to the control that opened it (account menu, row actions). Built on [DropdownMenu]:
 * paper fill, 1 dp line border, radius 12, rows 48 dp tall. Pass [entries] in order. Place it inside the
 * trigger's `Box`; the trigger owns `expanded` and gives TalkBack the "opens a menu" hint. Picking a row
 * calls its action, then [onDismiss].
 */
@Composable
fun ZanaMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    entries: List<ZanaMenuEntry>,
    modifier: Modifier = Modifier,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = modifier,
        shape = ZanaShapes.medium,
        containerColor = ZanaTheme.colors.paper,
        tonalElevation = 0.dp,
        shadowElevation = ZanaSpace.s,
        border = BorderStroke(1.dp, ZanaTheme.colors.line),
    ) {
        entries.forEach { entry ->
            when (entry) {
                ZanaMenuDivider -> ZanaMenuSeparator()
                is ZanaMenuItem ->
                    ZanaMenuRow(entry) {
                        entry.onClick()
                        onDismiss()
                    }
            }
        }
    }
}

/** One menu row, 48 dp tall. */
@Composable
internal fun ZanaMenuRow(
    item: ZanaMenuItem,
    onClick: () -> Unit,
) {
    val colors = ZanaTheme.colors
    val tint = if (item.destructive) colors.red else colors.ink
    DropdownMenuItem(
        text = { Text(item.label, style = ZanaTheme.type.body) },
        onClick = onClick,
        modifier = Modifier.heightIn(min = ZanaSize.touch),
        leadingIcon = item.icon?.let { icon -> { Icon(icon, contentDescription = null) } },
        enabled = item.enabled,
        colors =
            MenuDefaults.itemColors(
                textColor = tint,
                leadingIconColor = tint,
                disabledTextColor = colors.ink3,
                disabledLeadingIconColor = colors.ink3,
            ),
    )
}

@Composable
internal fun ZanaMenuSeparator() {
    HorizontalDivider(modifier = Modifier.padding(vertical = ZanaSpace.xs), color = ZanaTheme.colors.line)
}
