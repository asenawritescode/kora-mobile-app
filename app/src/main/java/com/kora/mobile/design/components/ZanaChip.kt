package com.kora.mobile.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** Quick filter or choice chip: a toggle with the sel fill and accent border when [selected]. Touch area 48 dp. */
@Composable
fun ZanaChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: String? = null,
) {
    val colors = ZanaTheme.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = label, style = ZanaTheme.type.smallStrong)
                if (count != null) {
                    Spacer(Modifier.width(ZanaSpace.xs))
                    Text(text = count, style = ZanaTheme.type.small, color = colors.ink3)
                }
            }
        },
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(ZanaRadius.pill),
        colors =
            FilterChipDefaults.filterChipColors(
                containerColor = colors.paper,
                labelColor = colors.ink2,
                selectedContainerColor = colors.sel,
                selectedLabelColor = colors.ink,
            ),
        border =
            FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selected,
                borderColor = colors.line2,
                selectedBorderColor = colors.accent,
                borderWidth = 1.dp,
                selectedBorderWidth = 1.dp,
            ),
    )
}

/** Applied filter: the pill is not a button; the × is, a 48 dp target named [removeLabel] for TalkBack. */
@Composable
fun ZanaRemovableChip(
    label: String,
    removeLabel: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    Box(modifier = modifier.height(ZanaSize.touch), contentAlignment = Alignment.Center) {
        Row(
            modifier =
                Modifier
                    .height(ZanaSize.chip)
                    .background(colors.sel, RoundedCornerShape(ZanaRadius.pill))
                    .border(1.dp, colors.accent, RoundedCornerShape(ZanaRadius.pill))
                    .padding(start = ZanaSpace.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = ZanaTheme.type.smallStrong, color = colors.ink)
            Box(
                modifier =
                    Modifier
                        .requiredSize(ZanaSize.touch)
                        .clickable(role = Role.Button, onClick = onRemove)
                        .semantics { contentDescription = removeLabel },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = null,
                    modifier = Modifier.size(ZanaSpace.l),
                    tint = colors.ink2,
                )
            }
        }
    }
}
