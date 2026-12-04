package com.kora.mobile.frame

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.NavTab
import com.kora.mobile.domain.TabKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaNavigationBarTest {
    @get:Rule
    val rule = createComposeRule()

    private fun bar(
        frame: FrameModel,
        current: String?,
        onTab: (NavTab) -> Unit = {},
        onMenu: () -> Unit = {},
    ) {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaNavigationBar(tabs = frame.tabs, currentRoute = current, onTab = onTab, onMenu = onMenu)
            }
        }
    }

    @Test
    fun tillShopShowsTillApprovalsModuleAndMenu() {
        bar(NavigationFixtures.tillShop, current = "/workspace/till")
        rule.onNode(hasClickAction() and hasText("Till")).assertIsSelected()
        rule.onNode(hasClickAction() and hasText("Approvals")).assertHasClickAction()
        rule.onNode(hasClickAction() and hasText("Stock")).assertHasClickAction()
        rule.onNode(hasClickAction() and hasText("Menu")).assertHasClickAction()
    }

    @Test
    fun noTillShopHasNoTillOrApprovalsTab() {
        bar(NavigationFixtures.noTillShop, current = null)
        rule.onNode(hasClickAction() and hasText("Sales")).assertHasClickAction()
        rule.onNode(hasClickAction() and hasText("Stock")).assertHasClickAction()
        rule.onNode(hasClickAction() and hasText("Menu")).assertHasClickAction()
        assertTrue(rule.onAllNodes(hasText("Till")).fetchSemanticsNodes().isEmpty())
        assertTrue(rule.onAllNodes(hasText("Approvals")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun itemsAreAtLeast48DpHigh() {
        bar(NavigationFixtures.tillShop, current = null)
        rule.onNode(hasClickAction() and hasText("Menu")).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun tappingATabReportsThatTabAndTappingMenuOpensMenu() {
        val tapped = mutableListOf<NavTab>()
        var menuTaps = 0
        bar(NavigationFixtures.tillShop, current = null, onTab = { tapped += it }, onMenu = { menuTaps++ })
        rule.onNode(hasClickAction() and hasText("Stock")).performClick()
        rule.onNode(hasClickAction() and hasText("Menu")).performClick()
        rule.waitForIdle()
        assertEquals(listOf(TabKind.Module), tapped.map { it.kind })
        assertEquals(1, menuTaps)
    }

    @Test
    fun newFabIsClickableWhenThePageCanCreate() {
        var clicks = 0
        rule.setContent {
            ZanaTheme(dark = false) { NewFab(onClick = { clicks++ }) }
        }
        rule.onNodeWithContentDescription("New").assertHasClickAction().performClick()
        rule.waitForIdle()
        assertEquals(1, clicks)
    }

    @Test
    fun newFabIsAbsentWhenThePageCannotCreate() {
        rule.setContent {
            ZanaTheme(dark = false) { NewFab(onClick = {}, canCreate = false) }
        }
        assertTrue(rule.onAllNodesWithContentDescription("New").fetchSemanticsNodes().isEmpty())
    }
}
