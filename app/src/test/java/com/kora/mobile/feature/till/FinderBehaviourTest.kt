package com.kora.mobile.feature.till

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotSelected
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
            onFilterChange = { filters += it },
            onUseSuggestion = { suggestions += it },
            onToggleInStock = { stockToggles++ },
            onScan = { scans++ },
        )
    private val queries = mutableListOf<String>()
    private val filters = mutableListOf<FinderFilter>()
    private val suggestions = mutableListOf<String>()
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
    fun chipsReportTheChosenFilter() {
        show(baseState())
        rule.onNodeWithText("Recent").performClick()
        rule.onNodeWithText("Flour").performClick()
        rule.onNodeWithText("All").performClick()
        assertEquals(listOf(FinderFilter.Recent, FinderFilter.Category("flour"), FinderFilter.All), filters)
    }

    @Test
    fun theChosenChipIsSelectedAndOthersAreNot() {
        show(baseState().copy(filter = FinderFilter.Category("flour")))
        rule.onNodeWithText("Flour").assertIsSelected()
        rule.onNodeWithText("All").assertIsNotSelected()
        rule.onNodeWithText("Favourites").assertIsNotSelected()
    }

    @Test
    fun favouritesAndRecentChipsAreHiddenWhenThereAreNone() {
        show(baseState().copy(favourites = emptyList(), recent = emptyList()))
        rule.onNodeWithText("All").assertExists()
        rule.onNodeWithText("Favourites").assertDoesNotExist()
        rule.onNodeWithText("Recent").assertDoesNotExist()
        rule.onNodeWithText("Flour").assertExists()
    }

    @Test
    fun theFavouritesHelperTextIsGone() {
        show(baseState().copy(filter = FinderFilter.Favourites, shelf = Favourites))
        rule.onNodeWithText("Favourites are", substring = true).assertDoesNotExist()
    }

    @Test
    fun chipsStayWhileSearching() {
        show(baseState().copy(query = "unga", results = FinderResults(FlourResults)))
        rule.onNodeWithText("All").assertExists()
        rule.onNodeWithText("Flour").assertExists()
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

    /** Two category chips fit the row; a chip half scrolled off the edge has a clipped touch area by design. */
    private fun fewChips() = baseState().copy(categories = Categories.take(2))

    @Test
    fun everyTouchTargetIsAtLeast48Dp() {
        val states =
            listOf(
                fewChips(),
                fewChips().copy(filter = FinderFilter.Recent, shelf = Recent),
                fewChips().copy(filter = FinderFilter.Category("flour"), shelf = DairyItems),
                fewChips().copy(query = "unga", results = FinderResults(FlourResults, total = 40)),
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
        show(FinderState(currency = TestCurrency))
        show(FinderState(currency = TestCurrency, filter = FinderFilter.Recent))
        rule.onNodeWithText("Search name, code or barcode").assertExists()
    }
}
