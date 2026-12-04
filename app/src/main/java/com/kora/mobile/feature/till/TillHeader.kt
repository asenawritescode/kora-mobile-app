package com.kora.mobile.feature.till

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaMenu
import com.kora.mobile.design.components.ZanaMenuEntry
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.ZanaTillSize
import com.kora.mobile.design.theme.zanaKeyFocus

/**
 * The till's own header: back, "Till" title, the connection chip and the ⋯ button. The button is drawn when
 * [onMenu] is set (it opens the till menu sheet) or [menu] has entries (a small dropdown); with neither, it is not.
 * Which rows exist comes from what the Engine publishes for this user.
 */
@Composable
fun TillHeader(
    connection: TillConnection,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    menu: List<ZanaMenuEntry> = emptyList(),
    onMenu: (() -> Unit)? = null,
) {
    val colors = ZanaTheme.colors
    Column(modifier = modifier.fillMaxWidth().background(colors.paper)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(ZanaTillSize.headerHeight)
                    .padding(start = ZanaSpace.s, end = ZanaSpace.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ZanaSpace.compact),
        ) {
            TillTouch(
                onClick = onBack,
                description = stringResource(R.string.till_header_back),
                radius = ZanaRadius.md,
            ) {
                Glyph(Icons.AutoMirrored.Filled.KeyboardArrowLeft)
            }
            Text(
                text = stringResource(R.string.till_header_title),
                style = ZanaTheme.type.subheading,
                color = colors.ink,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.weight(1f))
            ConnectionChip(connection)
            if (menu.isNotEmpty() || onMenu != null) TillMenuButton(menu, onMenu)
        }
        HorizontalDivider(thickness = ZanaBorder.hairline, color = colors.line)
    }
}

@Composable
private fun ConnectionChip(connection: TillConnection) {
    val colors = ZanaTheme.colors
    val online = connection == TillConnection.Online
    val fill = if (online) colors.successTint else colors.amberTint
    val ink = if (online) colors.successInk else colors.amberInk
    val label = stringResource(if (online) R.string.till_header_online else R.string.till_header_offline)
    Row(
        modifier =
            Modifier
                .height(ZanaTillSize.connectionChip)
                .background(fill, RoundedCornerShape(ZanaRadius.pill))
                .padding(horizontal = ZanaSpace.compact)
                .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaTillSize.chipGap),
    ) {
        Box(Modifier.size(ZanaSize.statusDot).background(ink, CircleShape))
        Text(text = label, style = ZanaTheme.type.caption, color = ink, maxLines = 1)
    }
}

@Composable
private fun TillMenuButton(
    entries: List<ZanaMenuEntry>,
    onMenu: (() -> Unit)?,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val colors = ZanaTheme.colors
    Box {
        TillTouch(
            onClick = { if (onMenu != null) onMenu() else open = true },
            description = stringResource(R.string.till_header_menu),
            radius = ZanaRadius.md,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(ZanaTillSize.outlinedControl)
                        .background(colors.paper, RoundedCornerShape(ZanaRadius.md))
                        .border(BorderStroke(ZanaBorder.hairline, colors.line2), RoundedCornerShape(ZanaRadius.md)),
                contentAlignment = Alignment.Center,
            ) {
                Glyph(Icons.Filled.MoreHoriz)
            }
        }
        ZanaMenu(expanded = open, onDismiss = { open = false }, entries = entries)
    }
}

/** A decorative icon: the control around it carries the name for TalkBack. */
@Composable
internal fun Glyph(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = ZanaSize.icon,
    tint: Color = ZanaTheme.colors.ink,
) {
    Icon(icon, contentDescription = null, modifier = modifier.size(size), tint = tint)
}

/**
 * A control with a touch area of at least 48 dp. The board draws many till controls smaller (36 px); the drawn
 * shape goes inside [content] and this box keeps the tap area at 48 dp.
 */
@Composable
internal fun TillTouch(
    onClick: () -> Unit,
    radius: Dp,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier
                .defaultMinSize(ZanaSize.touch, ZanaSize.touch)
                .zanaKeyFocus(radius)
                .clip(RoundedCornerShape(radius))
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .then(description?.let { Modifier.semantics { contentDescription = it } } ?: Modifier),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
