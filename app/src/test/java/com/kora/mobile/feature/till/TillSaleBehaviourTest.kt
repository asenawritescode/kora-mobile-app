package com.kora.mobile.feature.till

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.kora.mobile.data.NumberSupply
import com.kora.mobile.data.SaleNumber
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.components.ZanaMenuItem
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class TillSaleBehaviourTest {
    @get:Rule
    val rule = createComposeRule()

    private fun show(content: @Composable () -> Unit) = rule.setContent { ZanaTheme(dark = false, content = content) }

    private fun assertEveryTapTargetIs48() {
        val taps = rule.onAllNodes(hasClickAction())
        val count = taps.fetchSemanticsNodes().size
        assertTrue(count > 0)
        for (i in 0 until count) taps[i].assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun headerSaysOnlineOrOfflineAndGoesBack() {
        var back = 0
        var connection by mutableStateOf(TillConnection.Online)
        show { TillHeader(connection = connection, onBack = { back++ }) }
        rule.onNodeWithText("Till").assertExists()
        rule.onNodeWithText("Online").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, back)
        connection = TillConnection.Offline
        rule.onNodeWithText("Offline").assertExists()
        rule.onAllNodesWithText("Online").assertCountEquals(0)
        assertEveryTapTargetIs48()
    }

    @Test
    fun headerHasNoMenuButtonWithoutEntries() {
        show { TillHeader(connection = TillConnection.Online, onBack = {}) }
        rule.onAllNodesWithContentDescription("Till menu").assertCountEquals(0)
    }

    @Test
    fun headerMenuListsPublishedEntries() {
        var picked = 0
        show {
            TillHeader(
                connection = TillConnection.Online,
                onBack = {},
                menu = listOf(ZanaMenuItem("Close till", { picked++ }, Icons.Outlined.Settings)),
            )
        }
        assertEveryTapTargetIs48()
        rule.onNodeWithContentDescription("Till menu").performClick()
        rule.onNodeWithText("Close till").performClick()
        assertEquals(1, picked)
    }

    @Test
    fun saleBarSummarisesTheSaleAndOpensTheSheet() {
        var opened = 0
        val cart = TillSaleFixtures.cartLines.map { it.line }
        show { SaleBar(cart.sumOf { it.quantity }, Money(985), TillSaleFixtures.currency, onReview = { opened++ }) }
        rule.onNodeWithText("6 items").assertExists()
        rule.onNodeWithText("KES 985").assertExists()
        rule.onNodeWithText("Review").assertExists()
        rule.onNodeWithContentDescription("Review the sale: 6 items, KES 985").performClick()
        assertEquals(1, opened)
        assertEveryTapTargetIs48()
    }

    @Test
    fun emptySaleBarDoesNothing() {
        var opened = 0
        show { SaleBar(0, Money(0), TillSaleFixtures.currency, onReview = { opened++ }) }
        rule.onNodeWithText("0 items").assertExists()
        rule.onNodeWithContentDescription("Review the sale: 0 items, KES 0").assertIsNotEnabled().performClick()
        assertEquals(0, opened)
    }

    @Test
    fun sheetShowsLinesTotalAndTheSaleNumber() {
        show { SaleSheetPanel(TillSaleFixtures.sheet(), TillSaleFixtures.noActions()) }
        rule.onNodeWithText("S-0430").assertExists()
        rule.onNodeWithText("Unga 2 kg").assertExists()
        rule.onNodeWithText("KES 460").assertExists()
        rule.onNodeWithText("KES 230 each").assertExists()
        rule.onNodeWithText("6 items").assertExists()
        rule.onAllNodesWithText("KES 985").assertCountEquals(2)
        rule.onNodeWithText("Total").assertExists()
        rule.onNodeWithText("Take payment").assertIsEnabled()
        assertEveryTapTargetIs48()
    }

    @Test
    fun sheetWithoutANumberIsANewSale() {
        show { SaleSheetPanel(TillSaleFixtures.sheet(number = null), TillSaleFixtures.noActions()) }
        rule.onNodeWithText("New sale").assertExists()
        rule.onNodeWithText("Take payment").assertIsNotEnabled()
    }

    @Test
    fun steppersRemoveAndHoldReportTheirLine() {
        val log = mutableListOf<String>()
        val actions =
            SaleSheetActions(
                onClose = { log += "close" },
                onHold = { log += "hold" },
                onSetQuantity = { key, quantity -> log += "set $key $quantity" },
                onRemove = { key -> log += "remove $key" },
                onTakePayment = { log += "pay" },
            )
        show { SaleSheetPanel(TillSaleFixtures.sheet(), actions) }
        rule.onNodeWithContentDescription("Quantity of Unga 2 kg").assertExists()
        rule.onAllNodesWithContentDescription("One more")[0].performClick()
        rule.onAllNodesWithContentDescription("One less")[0].performClick()
        rule.onAllNodesWithContentDescription("One less")[1].performClick()
        rule.onNodeWithContentDescription("Remove Milk 500 ml").performClick()
        rule.onNodeWithText("Hold").performClick()
        rule.onNodeWithContentDescription("Back to items").performClick()
        rule.onNodeWithText("Take payment").performClick()
        assertEquals(
            listOf("set unga 3", "set unga 1", "remove oil", "remove milk", "hold", "close", "pay"),
            log,
        )
    }

    @Test
    fun emptySheetShowsTheStartLineAndCannotHoldOrPay() {
        show { SaleSheetPanel(TillSaleFixtures.sheet(lines = emptyList()), TillSaleFixtures.noActions()) }
        rule.onNodeWithText("Scan or tap a product to start.").assertExists()
        rule.onNodeWithText("Hold").assertIsNotEnabled()
        rule.onNodeWithText("Take payment").assertIsNotEnabled()
    }

    @Test
    fun moreThanInStockShowsTheErrorAndBlocksPayment() {
        val state = TillSaleFixtures.sheet(lines = TillSaleFixtures.stockErrorLines)
        show { SaleSheetPanel(state, TillSaleFixtures.noActions()) }
        // once on the line, once beside the button so a disabled button is never silent
        rule.onAllNodesWithText("Only 6 in stock. Lower the quantity, or count stock first.").assertCountEquals(2)
        rule.onAllNodesWithText("Only 6 in stock. Lower the quantity, or count stock first.")[1].assertIsDisplayed()
        rule.onNodeWithText("Take payment").assertIsNotEnabled()
        rule.onNodeWithText("8 items").assertExists()
        rule.onAllNodesWithText("KES 1,420").assertCountEquals(2)
    }

    @Test
    fun aSaleWithinStockShowsNoReasonBesideTheButton() {
        show { SaleSheetPanel(TillSaleFixtures.sheet(), TillSaleFixtures.noActions()) }
        rule.onAllNodesWithText("in stock.", substring = true).assertCountEquals(0)
        rule.onNodeWithText("Take payment").assertIsEnabled()
    }

    @Test
    fun saleNumberStatesShowAnAlertAndOnlyOutOfNumbersBlocksPayment() {
        val noNumber = TillSaleFixtures.sheet(number = SaleNumber.OutOfNumbers)
        show { SaleSheetPanel(noNumber, TillSaleFixtures.noActions()) }
        rule.onNodeWithText("No sale numbers left.", substring = true).assertExists()
        rule.onNodeWithText("Take payment").assertIsNotEnabled()
    }

    @Test
    fun lowSupplyWarnsButStillSells() {
        show {
            SaleSheetPanel(TillSaleFixtures.sheet(supply = NumberSupply.Low(8)), TillSaleFixtures.noActions())
        }
        rule.onNodeWithText("Only 8 sale numbers left.", substring = true).assertExists()
        rule.onNodeWithText("Take payment").assertIsEnabled()
    }

    @Test
    fun lastNumberWarnsButStillSells() {
        show {
            SaleSheetPanel(TillSaleFixtures.sheet(supply = NumberSupply.Exhausted), TillSaleFixtures.noActions())
        }
        rule.onNodeWithText("This is the last sale number.", substring = true).assertExists()
        rule.onNodeWithText("Take payment").assertIsEnabled()
    }
}
