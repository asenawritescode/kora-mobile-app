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
        creatable: Map<String, String> = emptyMap(),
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
                    pages =
                        FramePages(
                            page = { Text("List of ${it.route}") },
                            recordForm = { Text("Form of ${it.type}") },
                            menu = { Text("Menu page") },
                            notifications = { Text("Notifications page") },
                        ),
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
    fun theTillIsFullScreenWithNeitherTopBarNorBottomBar() {
        show(NavigationFixtures.tillShop, Till("/workspace/till"))
        // The till draws its own header and, as on the WS-Till board, no bottom bar.
        for (label in listOf("Today", "Approvals", "Menu")) rule.onNodeWithText(label).assertDoesNotExist()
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

    private fun newButtonShown(creatable: Map<String, String>): Boolean {
        val asked = mutableListOf<String>()
        show(NavigationFixtures.noTillShop, Page("/workspace/item"), creatable, asked)
        assertEquals(listOf("/workspace/item"), asked)
        return rule.onAllNodesWithContentDescription("New").fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun theNewButtonShowsWhenTheEngineAllowedCreateOnThatPage() =
        assertTrue(newButtonShown(mapOf("/workspace/item" to "item")))

    @Test
    fun theNewButtonStaysHiddenWhenTheEngineDidNotSayYes() = assertFalse(newButtonShown(emptyMap()))

    @Test
    fun theNewButtonStaysHiddenWhenAnotherPageWasAllowed() =
        assertFalse(newButtonShown(mapOf("/workspace/other" to "other")))

    @Test
    fun theNewButtonNeverShowsOnToday() {
        show(NavigationFixtures.noTillShop, Today, creatable = mapOf("today" to "x", "/workspace/item" to "item"))
        rule.onAllNodesWithContentDescription("New").assertCountEquals(0)
    }

    private fun newOpensTheFormOf(
        model: FrameModel,
        route: String,
        type: String,
    ) {
        // The route tail and the type differ, so a route built from the tail would open the wrong form.
        show(model, Page(route), mapOf(route to type))
        rule.onNodeWithText("List of $route").assertExists()
        rule.onNodeWithContentDescription("New").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Form of $type").assertExists()
        rule.onNodeWithContentDescription("Search").assertDoesNotExist()
        rule.onAllNodesWithContentDescription("New").assertCountEquals(0)
    }

    @Test
    fun newOpensTheTypeFormInAShopWithoutATill() =
        newOpensTheFormOf(NavigationFixtures.noTillShop, "/workspace/item", "stock-line")

    @Test
    fun newOpensTheTypeFormInAShopWithATill() =
        newOpensTheFormOf(NavigationFixtures.tillShop, "/workspace/sales", "receipt")
}
