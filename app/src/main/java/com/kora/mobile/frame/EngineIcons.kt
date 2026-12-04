package com.kora.mobile.frame

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Today
import androidx.compose.ui.graphics.vector.ImageVector
import com.kora.mobile.domain.NavTab
import com.kora.mobile.domain.TabKind

/**
 * Icon names the Engine publishes (lower-case, kebab-case, see [com.kora.mobile.domain.NavigationModel])
 * mapped to Material Symbols. The navigation bar and the Menu both read this one map; a missing or
 * unknown name gets the neutral symbol, never a crash or a gap.
 */
internal object EngineIcons {
    private val neutral: ImageVector = Icons.Outlined.Apps

    private val symbols: Map<String, ImageVector> =
        mapOf(
            "flag" to Icons.Outlined.Flag,
            "receipt" to Icons.Outlined.Receipt,
            "users" to Icons.Outlined.Group,
            "cart" to Icons.Outlined.ShoppingCart,
            "shopping-cart" to Icons.Outlined.ShoppingCart,
            "boxes" to Icons.Outlined.Inventory2,
            "package" to Icons.Outlined.Inventory2,
            "box" to Icons.Outlined.Inventory2,
            "arrow-left-right" to Icons.Outlined.SwapHoriz,
            "chart" to Icons.Outlined.BarChart,
            "settings" to Icons.Outlined.Settings,
            "star" to Icons.Outlined.Star,
            "dashboard" to Icons.Outlined.Dashboard,
            "file-text" to Icons.Outlined.Description,
            "wallet" to Icons.Outlined.AccountBalanceWallet,
            "truck" to Icons.Outlined.LocalShipping,
            "today" to Icons.Outlined.Today,
        )

    /** The symbol of an Engine icon [name]; null or unknown gives the neutral symbol. */
    fun symbol(name: String?): ImageVector = name?.let(symbols::get) ?: neutral

    /** The symbol of a tab: approvals always get the flag; otherwise its icon name decides. */
    fun symbol(tab: NavTab): ImageVector =
        when (tab.kind) {
            TabKind.Approvals -> Icons.Outlined.Flag
            else -> symbol(tab.icon)
        }
}
