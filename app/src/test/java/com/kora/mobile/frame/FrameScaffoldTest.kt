package com.kora.mobile.frame

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.navigation.FramePages
import com.kora.mobile.navigation.Page
import com.kora.mobile.navigation.Till
import com.kora.mobile.navigation.Today
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FrameScaffoldTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var controller: NavHostController

    private fun show(
        model: FrameModel,
        start: Any,
        creatable: Set<String> = emptySet(),
        asked: MutableList<String> = mutableListOf(),
    ) {
        rule.setContent {
            ZanaTheme(dark = false) {
                controller = rememberNavController()
                FrameScaffold(
                    model = model,
                    navController = controller,
                    startDestination = start,
                    creatable = creatable,
                    hasUnread = false,
                    onCheckCreate = { asked += it },
                    pages = FramePages(menu = { Text("Menu page") }, notifications = { Text("Notifications page") }),
                )
            }
        }
        rule.waitForIdle()
    }

    private fun todayTabSelected() = rule.onNode(hasText("Today") and isSelectable()).assertIsSelected()

    @Test
    fun aShopWithoutATillOpensOnTodayWithItsOwnTabs() {
        show(NavigationFixtures.noTillShop, Today)
        todayTabSelected()
        for (label in listOf("Sales", "Stock", "Menu")) rule.onNodeWithText(label).assertExists()
        rule.onAllNodesWithText("Approvals").assertCountEquals(0)
        rule.onNodeWithContentDescription("Search").assertExists()
    }

    @Test
    fun aTillShopKeepsTheTillFirstAndShowsApprovals() {
        show(NavigationFixtures.tillShop, Till("/workspace/till"))
        rule.onNode(hasText("Till") and isSelectable()).assertIsSelected()
        for (label in listOf("Today", "Approvals", "Menu")) rule.onNodeWithText(label).assertExists()
        // The till draws its own header: no top bar, so no search or bell here.
        rule.onNodeWithContentDescription("Search").assertDoesNotExist()
    }

    @Test
    fun menuOpensFullScreenAndSystemBackReturns() {
        show(NavigationFixtures.noTillShop, Today)
        rule.onNodeWithText("Menu").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Menu page").assertExists()
        rule.onNodeWithText("Stock").assertDoesNotExist()
        rule.runOnUiThread { controller.popBackStack() }
        rule.waitForIdle()
        todayTabSelected()
    }

    @Test
    fun bellOpensNotificationsWithUpAndNoBar() {
        show(NavigationFixtures.noTillShop, Today)
        rule.onNode(hasContentDescription("Notifications")).performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Notifications page").assertExists()
        rule.onNodeWithContentDescription("Back").assertExists()
        rule.onNodeWithText("Menu").assertDoesNotExist()
    }

    private fun newButtonShown(creatable: Set<String>): Boolean {
        val asked = mutableListOf<String>()
        show(NavigationFixtures.noTillShop, Page("/workspace/item"), creatable, asked)
        assertEquals(listOf("/workspace/item"), asked)
        return rule.onAllNodesWithContentDescription("New").fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun theNewButtonShowsWhenTheEngineAllowedCreateOnThatPage() = assertTrue(newButtonShown(setOf("/workspace/item")))

    @Test
    fun theNewButtonStaysHiddenWhenTheEngineDidNotSayYes() = assertFalse(newButtonShown(emptySet()))

    @Test
    fun theNewButtonStaysHiddenWhenAnotherPageWasAllowed() = assertFalse(newButtonShown(setOf("/workspace/other")))

    @Test
    fun theNewButtonNeverShowsOnToday() {
        show(NavigationFixtures.noTillShop, Today, creatable = setOf("today", "/workspace/item"))
        rule.onAllNodesWithContentDescription("New").assertCountEquals(0)
    }
}
