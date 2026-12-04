package com.kora.mobile.feature.till

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE_QUALIFIERS)
class FinderBehaviourTest {
    @get:Rule
    val rule = createComposeRule()

    private val added = mutableListOf<Pair<String, Int>>()
    private val actions =
        FinderActions(
            onAdd = { item, quantity -> added += item.key to quantity },
            onQueryChange = { queries += it },
            onTabChange = { tabs += it },
            onOpenCategory = { opened += it.id },
            onAllCategories = { allClicks++ },
            onUseSuggestion = { suggestions += it },
            onToggleInStock = { stockToggles++ },
            onScan = { scans++ },
        )
    private val queries = mutableListOf<String>()
    private val tabs = mutableListOf<FinderTab>()
    private val opened = mutableListOf<String>()
    private val suggestions = mutableListOf<String>()
    private var allClicks = 0
    private var stockToggles = 0
    private var scans = 0

    private var current: MutableState<FinderState>? = null

    /** Draws [state]; a second call changes the state of the same composition. */
    private fun show(state: FinderState) {
        current?.let {
            it.value = state
            rule.waitForIdle()
            return
        }
        val created = mutableStateOf(state)
        current = created
        rule.setContent {
            ZanaTheme(dark = false) { Finder(created.value, actions, Modifier.fillMaxSize()) }
        }
    }

    @Test
    fun tappingATileAddsOneAndNamesItForTalkBack() {
        show(baseState())
        rule.onNodeWithContentDescription("Add Jogoo maize flour 2 kg, KES 160").performClick()
        assertEquals(listOf("jogoo" to 1), added)
    }

    @Test
    fun tabsReportTheChosenTab() {
        show(baseState())
        rule.onNodeWithText("Recent").performClick()
        rule.onNodeWithText("Categories").performClick()
        assertEquals(listOf(FinderTab.Recent, FinderTab.Categories), tabs)
    }

    @Test
    fun typedQuantityIsAddedByRowAndShownOnTheButtonAndBadge() {
        show(baseState().copy(query = "3 jogoo 2", results = FinderResults(FlourResults)))
        rule.onNodeWithText("Adds 3").assertExists()
        rule.onAllNodesWithContentDescription("Add Pembe wheat flour 2 kg, KES 220")[0].performClick()
        assertEquals(listOf("pembe" to 3), added)
    }

    @Test
    fun keyboardDoneAddsTheActiveRowWithTheTypedQuantity() {
        show(baseState().copy(query = "2 flour", results = FinderResults(FlourResults, activeIndex = 1)))
        rule.onNodeWithContentDescription("Search").performImeAction()
        assertEquals(listOf("pembe" to 2), added)
    }

    @Test
    fun typingReportsEachChangeAndClearEmptiesTheField() {
        show(baseState())
        rule.onNodeWithContentDescription("Search").performTextInput("su")
        assertEquals(listOf("su"), queries)
        show(baseState().copy(query = "su", results = FinderResults(FlourResults)))
        rule.onNodeWithContentDescription("Clear search").performClick()
        assertEquals("", queries.last())
    }

    @Test
    fun noResultsOffersTheSuggestionOnlyWhenThereIsOne() {
        show(baseState().copy(query = "ugna", results = FinderResults(emptyList(), suggestion = "unga")))
        rule.onNodeWithText("Nothing called “ugna”").assertExists()
        rule.onNodeWithText("Did you mean “unga”?").assertExists()
        rule.onNodeWithText("Search “unga”").performClick()
        assertEquals(listOf("unga"), suggestions)
    }

    @Test
    fun noResultsWithoutASuggestionAsksToCheckTheSpelling() {
        show(baseState().copy(query = "zzz", results = FinderResults(emptyList())))
        rule.onNodeWithText("Check the spelling, or try the code on the shelf label.").assertExists()
        rule.onNodeWithText("Search “zzz”").assertDoesNotExist()
    }

    @Test
    fun inStockChipTogglesAndShowsItsState() {
        show(baseState().copy(query = "unga", inStockOnly = true, results = FinderResults(FlourResults)))
        rule.onNodeWithText("In stock only").assertIsSelected()
        rule.onNodeWithText("In stock only").performClick()
        assertEquals(1, stockToggles)
    }

    @Test
    fun categoriesOpenAndAllGoesBack() {
        show(baseState().copy(tab = FinderTab.Categories))
        rule.onNodeWithText("Dairy").performClick()
        assertEquals(listOf("dairy"), opened)
        rule.onNodeWithText("All").performClick()
        assertEquals(1, allClicks)
    }

    @Test
    fun cameraButtonIsHiddenWhenScanIsNotAvailable() {
        show(baseState().copy(scanAvailable = false))
        rule.onNodeWithContentDescription("Scan with the camera").assertDoesNotExist()
    }

    @Test
    fun cameraButtonScans() {
        show(baseState())
        rule.onNodeWithContentDescription("Scan with the camera").performClick()
        assertEquals(1, scans)
    }

    @Test
    fun everyTouchTargetIsAtLeast48Dp() {
        val states =
            listOf(
                baseState(),
                baseState().copy(tab = FinderTab.Recent),
                baseState().copy(tab = FinderTab.Categories),
                baseState().copy(tab = FinderTab.Categories, openCategory = Categories[4], categoryItems = DairyItems),
                baseState().copy(query = "unga", results = FinderResults(FlourResults, total = 40)),
            )
        val minimum = with(rule.density) { 48.dp.toPx() } - 1f
        for (state in states) {
            show(state)
            for (node in rule.onAllNodes(hasClickAction()).fetchSemanticsNodes()) {
                val touch = node.touchBoundsInRoot
                assertTrue("height ${touch.height}", touch.height >= minimum)
                assertTrue("width ${touch.width}", touch.width >= minimum)
            }
        }
    }

    @Test
    fun emptyListsDrawWithoutCrashing() {
        for (tab in FinderTab.entries) {
            show(FinderState(currency = TestCurrency, tab = tab))
        }
        rule.onNodeWithText("Search name, code or barcode").assertExists()
    }
}
