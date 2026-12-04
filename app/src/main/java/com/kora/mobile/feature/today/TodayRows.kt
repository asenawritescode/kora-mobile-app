package com.kora.mobile.feature.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.kora.mobile.R
import com.kora.mobile.data.AttentionItem
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaSkeleton
import com.kora.mobile.design.components.zanaPlaceholder
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.frame.EngineIcons

private const val SKELETON_ROWS = 3

/** Card-row pattern: title, one detail line and a chevron; the whole row is the touch target. */
@Composable
internal fun AttentionRow(
    item: AttentionItem,
    onClick: () -> Unit,
) {
    val colors = ZanaTheme.colors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ZanaSize.touch)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = item.title, style = ZanaTheme.type.bodyStrong, color = colors.ink)
            if (item.detail.isNotBlank()) {
                Text(
                    text = item.detail,
                    style = ZanaTheme.type.small,
                    color = colors.ink3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Chevron()
    }
}

/** A 48 dp row: icon, module name, chevron. */
@Composable
internal fun AppRow(
    app: AppEntry,
    onClick: () -> Unit,
) {
    val colors = ZanaTheme.colors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ZanaSize.touch)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = ZanaSpace.l),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Icon(
            imageVector = EngineIcons.symbol(app.icon),
            contentDescription = null,
            tint = colors.ink2,
            modifier = Modifier.size(ZanaSize.icon),
        )
        Text(
            text = app.label,
            style = ZanaTheme.type.bodyStrong,
            color = colors.ink,
            modifier = Modifier.weight(1f).padding(vertical = ZanaSpace.s),
        )
        Chevron()
    }
}

@Composable
private fun Chevron() =
    Icon(
        imageVector = Icons.Outlined.ChevronRight,
        contentDescription = null,
        tint = ZanaTheme.colors.ink3,
        modifier = Modifier.size(ZanaSize.icon),
    )

@Composable
internal fun FailedAlert(
    title: String,
    text: String,
    onRetry: () -> Unit,
) {
    ZanaAlert(
        title = title,
        message = text,
        tone = ZanaAlertTone.Danger,
        announce = true,
        modifier = Modifier.padding(horizontal = ZanaSpace.l),
        action = {
            ZanaButton(
                label = stringResource(R.string.today_retry),
                onClick = onRetry,
                variant = ZanaButtonVariant.Secondary,
            )
        },
    )
}

/** Placeholder rows; the first carries the screen-reader label. */
@Composable
internal fun SkeletonRows(
    label: String,
    rowHeight: Dp,
    animated: Boolean,
) {
    Column(
        modifier = Modifier.padding(horizontal = ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        ZanaSkeleton(label = label, modifier = Modifier.fillMaxWidth().height(rowHeight), animated = animated)
        repeat(SKELETON_ROWS - 1) {
            Spacer(Modifier.fillMaxWidth().height(rowHeight).zanaPlaceholder(animated = animated))
        }
    }
}
