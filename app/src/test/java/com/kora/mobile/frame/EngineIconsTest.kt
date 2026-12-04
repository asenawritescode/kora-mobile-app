package com.kora.mobile.frame

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.ShoppingCart
import com.kora.mobile.domain.NavTab
import com.kora.mobile.domain.TabKind
import org.junit.Assert.assertSame
import org.junit.Test

class EngineIconsTest {
    private fun tab(
        kind: TabKind,
        icon: String?,
    ) = NavTab(kind, label = "Tab", route = "/workspace/x", icon = icon)

    @Test
    fun symbolFollowsTheTabKindAndIcon() {
        val cases =
            listOf(
                Triple("approvals always flagged", tab(TabKind.Approvals, icon = "cart"), Icons.Outlined.Flag),
                Triple("cart icon", tab(TabKind.Register, icon = "cart"), Icons.Outlined.ShoppingCart),
                Triple("boxes icon", tab(TabKind.Module, icon = "boxes"), Icons.Outlined.Inventory2),
                Triple("no icon is neutral", tab(TabKind.Module, icon = null), Icons.Outlined.Apps),
                Triple("unknown icon is neutral", tab(TabKind.Module, icon = "unicorn"), Icons.Outlined.Apps),
            )
        cases.forEach { (case, input, expected) ->
            assertSame(case, expected, EngineIcons.symbol(input))
        }
    }

    @Test
    fun menuIconNamesResolveToSymbols() {
        val cases =
            listOf(
                Triple("receipt", "receipt", Icons.Outlined.Receipt),
                Triple("kebab-case cart", "shopping-cart", Icons.Outlined.ShoppingCart),
                Triple("package shares boxes", "package", Icons.Outlined.Inventory2),
                Triple("null is neutral", null, Icons.Outlined.Apps),
                Triple("unknown is neutral", "unicorn", Icons.Outlined.Apps),
            )
        cases.forEach { (case, name, expected) ->
            assertSame(case, expected, EngineIcons.symbol(name))
        }
    }
}
