package com.kora.mobile.frame

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaColors
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.NavTab
import com.kora.mobile.domain.TabKind

/**
 * The bottom navigation bar: the tabs the navigation model gives (at most four), then Menu.
 * [currentRoute] selects its tab. Menu is never selected: it opens the full-screen Menu list.
 */
@Composable
fun ZanaNavigationBar(
    tabs: List<NavTab>,
    currentRoute: String?,
    onTab: (NavTab) -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(colors.paper)
                .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        HorizontalDivider(thickness = ZanaBorder.hairline, color = colors.line)
        NavigationBar(
            modifier = Modifier.height(ZanaSize.navigationBar),
            containerColor = colors.paper,
            windowInsets = WindowInsets(0),
        ) {
            tabs.forEach { tab ->
                NavTabItem(
                    tab = tab,
                    selected = tab.route == currentRoute,
                    onClick = { onTab(tab) },
                    colors = colors,
                )
            }
            NavigationBarItem(
                selected = false,
                onClick = onMenu,
                icon = {
                    Icon(Icons.Outlined.Menu, contentDescription = null, modifier = Modifier.size(ZanaSize.navIcon))
                },
                label = { Text(stringResource(R.string.frame_menu), style = ZanaTheme.type.tabLabel, maxLines = 1) },
                colors = itemColors(colors),
            )
        }
    }
}

@Composable
private fun RowScope.NavTabItem(
    tab: NavTab,
    selected: Boolean,
    onClick: () -> Unit,
    colors: ZanaColors,
) {
    val label =
        when (tab.kind) {
            TabKind.Approvals -> stringResource(R.string.frame_tab_approvals)
            else -> tab.label.orEmpty()
        }
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            BadgedBox(
                badge = {
                    tab.badge?.let { count ->
                        Badge(containerColor = colors.amberTint, contentColor = colors.amberInk) {
                            Text(count, style = ZanaTheme.type.caption, maxLines = 1)
                        }
                    }
                },
            ) {
                Icon(EngineIcons.symbol(tab), contentDescription = null, modifier = Modifier.size(ZanaSize.navIcon))
            }
        },
        label = { Text(label, style = ZanaTheme.type.tabLabel, maxLines = 1) },
        colors = itemColors(colors),
    )
}

@Composable
private fun itemColors(colors: ZanaColors): NavigationBarItemColors =
    NavigationBarItemDefaults.colors(
        selectedIconColor = colors.accent,
        selectedTextColor = colors.accent,
        indicatorColor = colors.sel,
        unselectedIconColor = colors.ink3,
        unselectedTextColor = colors.ink3,
    )
