package com.kora.mobile.frame

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaBadge
import com.kora.mobile.design.components.ZanaBadgeTone
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.ApprovalCount
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.GroupKind
import com.kora.mobile.domain.MenuGroup
import com.kora.mobile.domain.NavigationModel

/**
 * The full-screen Menu: the workspace header, then the Engine's groups in the order the model gives them, then the
 * Profile row last. Everything shown comes from [model], except the workspace name and the rows the UI always adds.
 * Groups without a label (headless and settings) are captioned by the UI. A settings row appears only when the model
 * has a settings group. [onSwitchWorkspace] null hides the switcher arrow.
 */
@Composable
fun MenuPage(
    model: FrameModel,
    workspaceName: String,
    onOpen: (route: String) -> Unit,
    onOpenProfile: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onSwitchWorkspace: (() -> Unit)? = null,
) {
    val colors = ZanaTheme.colors
    LazyColumn(
        modifier = modifier.fillMaxSize().background(colors.paper),
        contentPadding = PaddingValues(bottom = ZanaSpace.l),
    ) {
        item(key = "header") {
            MenuHeader(workspaceName, onSwitchWorkspace, onClose)
        }
        model.approvals?.let { approvals ->
            item(key = "approvals") {
                MenuRow(
                    label = stringResource(R.string.menu_approvals),
                    icon = Icons.Outlined.Flag,
                    badge = approvals.badge(),
                    onClick = { onOpen(NavigationModel.APPROVALS_ROUTE) },
                )
            }
        }
        items(model.menu, key = { group -> group.kind.name + group.label.orEmpty() }) { group ->
            MenuSection(group, onOpen)
        }
        item(key = "profile") {
            HorizontalDivider(color = colors.lineFaint, modifier = Modifier.padding(top = ZanaSpace.s))
            MenuRow(
                label = stringResource(R.string.menu_profile),
                icon = Icons.Outlined.Person,
                onClick = onOpenProfile,
            )
        }
    }
}

@Composable
private fun MenuHeader(
    workspaceName: String,
    onSwitchWorkspace: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val colors = ZanaTheme.colors
    val type = ZanaTheme.type
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = ZanaSpace.l, end = ZanaSpace.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val nameBase = Modifier.weight(1f, fill = false).heightIn(min = ZanaSize.touch)
        val nameModifier =
            if (onSwitchWorkspace != null) {
                nameBase.clickable(role = Role.Button, onClick = onSwitchWorkspace)
            } else {
                nameBase
            }
        Row(modifier = nameModifier, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = workspaceName,
                style = type.subheading,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onSwitchWorkspace != null) {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.menu_switch_workspace),
                    tint = colors.ink2,
                    modifier = Modifier.padding(start = ZanaSpace.xs).size(ZanaSize.iconSmall),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        ZanaIconButton(
            icon = Icons.Outlined.Close,
            contentDescription = stringResource(R.string.menu_close),
            onClick = onClose,
        )
    }
}

@Composable
private fun MenuSection(
    group: MenuGroup,
    onOpen: (route: String) -> Unit,
) {
    val colors = ZanaTheme.colors
    val caption =
        group.label ?: stringResource(
            if (group.kind == GroupKind.Settings) R.string.menu_group_settings else R.string.menu_group_workspace,
        )
    Text(
        text = caption,
        style = ZanaTheme.type.caption,
        color = colors.ink3,
        modifier = Modifier.padding(start = ZanaSpace.l, end = ZanaSpace.l, top = ZanaSpace.l, bottom = ZanaSpace.xs),
    )
    group.items.forEach { item ->
        MenuRow(
            label = item.label,
            icon = menuIcon(item.icon),
            onClick = { onOpen(item.route) },
        )
    }
}

/** One 48 dp row: icon, label and an optional count. The whole row is the touch target. */
@Composable
private fun MenuRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    val colors = ZanaTheme.colors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = ZanaSize.touch)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = ZanaSpace.l),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.ink2,
            modifier = Modifier.size(ZanaSize.icon),
        )
        Text(
            text = label,
            style = ZanaTheme.type.bodyStrong,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        badge?.let { ZanaBadge(text = it, tone = ZanaBadgeTone.Warning) }
    }
}

private fun ApprovalCount.badge(): String? = if (count > 0) label else null

/** Engine icon names (kebab-case, see [NavigationModel]) mapped to Material symbols; others get a generic icon. */
private val menuIcons: Map<String, ImageVector> =
    mapOf(
        "flag" to Icons.Outlined.Flag,
        "receipt" to Icons.Outlined.Receipt,
        "users" to Icons.Outlined.Group,
        "shopping-cart" to Icons.Outlined.ShoppingCart,
        "package" to Icons.Outlined.Inventory2,
        "box" to Icons.Outlined.Inventory2,
        "arrow-left-right" to Icons.Outlined.SwapHoriz,
        "settings" to Icons.Outlined.Settings,
        "star" to Icons.Outlined.Star,
        "dashboard" to Icons.Outlined.Dashboard,
        "file-text" to Icons.Outlined.Description,
        "wallet" to Icons.Outlined.AccountBalanceWallet,
        "truck" to Icons.Outlined.LocalShipping,
    )

private fun menuIcon(name: String?): ImageVector = menuIcons[name.orEmpty()] ?: Icons.Outlined.Apps
