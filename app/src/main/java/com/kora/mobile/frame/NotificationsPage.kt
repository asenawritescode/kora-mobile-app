// Notifications list: the panel opened from the bell. Spec `notifications` (DS-Specs) and WS-App `notifications`,
// `notifications-empty`: a title with "Mark all as read", tabs All / Unread / Mentions, rows with an icon circle,
// text, time and an unread dot, an empty state, and a footer that links to notification settings.
package com.kora.mobile.frame

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Comment
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inventory
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaSegmented
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** What a notification is about. Chooses the icon and tint; the words come from the caller. */
enum class NotificationRowKind { Mention, Done, Flag, Stock, Summary, Other }

/** One notification as the list shows it. [time] is already worded ("5 min ago"). */
data class NotificationRow(
    val id: String,
    val kind: NotificationRowKind,
    val title: String,
    val detail: String,
    val time: String,
    val unread: Boolean,
)

/** The tabs above the list, in board order. */
enum class NotificationFilter { All, Unread, Mentions }

/**
 * The notifications list. It fills the height its host gives it and keeps no state of its own: the host holds
 * [rows] (read-only), the selected [filter] and reacts to [onFilterChange], [onOpen] (row id), [onMarkAllRead]
 * and [onOpenSettings] (null hides the settings button when the workspace has no settings page).
 */
@Composable
fun NotificationsPage(
    rows: List<NotificationRow>,
    filter: NotificationFilter,
    onFilterChange: (NotificationFilter) -> Unit,
    onOpen: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    val visible = rows.matching(filter)
    val tabLabels =
        listOf(
            stringResource(R.string.notifications_filter_all),
            stringResource(R.string.notifications_filter_unread, rows.count { it.unread }),
            stringResource(R.string.notifications_filter_mentions),
        )
    Column(modifier = modifier.fillMaxWidth().background(colors.paper)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.notifications_title),
                style = ZanaTheme.type.subheading,
                color = colors.ink,
            )
            ZanaButton(
                label = stringResource(R.string.notifications_mark_all_read),
                onClick = onMarkAllRead,
                variant = ZanaButtonVariant.Quiet,
            )
        }
        ZanaSegmented(
            options = tabLabels,
            selectedIndex = filter.ordinal,
            onSelect = { onFilterChange(NotificationFilter.entries[it]) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = ZanaSpace.l),
        )
        if (visible.isEmpty()) {
            EmptyNotifications(modifier = Modifier.weight(1f))
        } else {
            LazyColumn(modifier = Modifier.weight(1f).padding(top = ZanaSpace.s)) {
                items(visible, key = { it.id }) { row -> NotificationItemRow(row = row, onOpen = onOpen) }
            }
        }
        Footer(onOpenSettings = onOpenSettings)
    }
}

/** Rows the tab [selected] shows, in the order the caller gave them. */
internal fun List<NotificationRow>.matching(selected: NotificationFilter): List<NotificationRow> =
    when (selected) {
        NotificationFilter.All -> this
        NotificationFilter.Unread -> filter { it.unread }
        NotificationFilter.Mentions -> filter { it.kind == NotificationRowKind.Mention }
    }

@Composable
private fun NotificationItemRow(
    row: NotificationRow,
    onOpen: (String) -> Unit,
) {
    val colors = ZanaTheme.colors
    val type = ZanaTheme.type
    val unreadState = stringResource(R.string.notifications_state_unread)
    val (tint, ink) = kindColors(row.kind)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ZanaSize.touch)
                .background(if (row.unread) colors.sel else Color.Transparent)
                .clickable(role = Role.Button, onClick = { onOpen(row.id) })
                .semantics { if (row.unread) stateDescription = unreadState }
                .padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.m),
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(ZanaSpace.xxl).background(tint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = iconFor(row.kind),
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(ZanaSpace.l),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs),
        ) {
            Text(text = row.title, style = type.bodyStrong, color = colors.ink)
            Text(text = row.detail, style = type.small, color = colors.ink2)
            Text(text = row.time, style = type.small, color = colors.ink3)
        }
        if (row.unread) {
            Box(
                modifier =
                    Modifier
                        .padding(top = ZanaSpace.xs)
                        .size(ZanaSpace.s)
                        .background(colors.accent, CircleShape),
            )
        }
    }
}

@Composable
private fun EmptyNotifications(modifier: Modifier = Modifier) {
    val colors = ZanaTheme.colors
    val type = ZanaTheme.type
    Column(
        modifier = modifier.fillMaxWidth().padding(ZanaSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        Icon(
            imageVector = Icons.Outlined.Notifications,
            contentDescription = null,
            tint = colors.ink3,
            modifier = Modifier.size(ZanaSpace.xxl),
        )
        Text(
            text = stringResource(R.string.notifications_empty_title),
            style = type.subheading,
            color = colors.ink,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.notifications_empty_text),
            style = type.body,
            color = colors.ink3,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Footer(onOpenSettings: (() -> Unit)?) {
    val colors = ZanaTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = colors.line)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.m),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs),
        ) {
            Text(
                text = stringResource(R.string.notifications_footer),
                style = ZanaTheme.type.small,
                color = colors.ink3,
            )
            if (onOpenSettings != null) {
                ZanaButton(
                    label = stringResource(R.string.notifications_settings),
                    onClick = onOpenSettings,
                    variant = ZanaButtonVariant.Quiet,
                )
            }
        }
    }
}

private fun iconFor(kind: NotificationRowKind): ImageVector =
    when (kind) {
        NotificationRowKind.Mention -> Icons.Outlined.Comment
        NotificationRowKind.Done -> Icons.Outlined.Check
        NotificationRowKind.Flag -> Icons.Outlined.Flag
        NotificationRowKind.Stock -> Icons.Outlined.Inventory
        NotificationRowKind.Summary -> Icons.Outlined.BarChart
        NotificationRowKind.Other -> Icons.Outlined.Notifications
    }

/** Circle fill and icon colour for each kind, from the status tints. */
@Composable
private fun kindColors(kind: NotificationRowKind): Pair<Color, Color> {
    val colors = ZanaTheme.colors
    return when (kind) {
        NotificationRowKind.Mention -> colors.infoTint to colors.infoInk
        NotificationRowKind.Done -> colors.successTint to colors.successInk
        NotificationRowKind.Flag -> colors.amberTint to colors.amberInk
        NotificationRowKind.Stock -> colors.redTint to colors.redInk
        NotificationRowKind.Summary, NotificationRowKind.Other -> colors.slateTint to colors.slate
    }
}

@Preview(name = "Notifications light")
@Composable
private fun NotificationsPageLightPreview() = NotificationsPagePreview(dark = false)

@Preview(name = "Notifications dark", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun NotificationsPageDarkPreview() = NotificationsPagePreview(dark = true)

@Composable
private fun NotificationsPagePreview(dark: Boolean) {
    ZanaTheme(dark = dark) {
        NotificationsPage(
            rows = previewRows,
            filter = NotificationFilter.All,
            onFilterChange = {},
            onOpen = {},
            onMarkAllRead = {},
            onOpenSettings = {},
        )
    }
}

private val previewRows =
    listOf(
        NotificationRow(
            id = "1",
            kind = NotificationRowKind.Mention,
            title = "Mercy mentioned you on S-0426",
            detail = "“@Amina can you confirm the discount?”",
            time = "5 min ago",
            unread = true,
        ),
        NotificationRow(
            id = "2",
            kind = NotificationRowKind.Flag,
            title = "Discount of 15% waits for you",
            detail = "DSC-0007 by Joseph Kariuki",
            time = "20 min ago",
            unread = true,
        ),
        NotificationRow(
            id = "3",
            kind = NotificationRowKind.Done,
            title = "Peter’s refund was approved",
            detail = "By Amina Wanjiru",
            time = "2 days ago",
            unread = false,
        ),
    )
