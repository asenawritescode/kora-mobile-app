package com.kora.mobile.feature.records.list

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.records.Shown
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class RecordListScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val log = mutableListOf<String>()
    private val actions =
        RecordListActions(
            onOpen = { log += "open:$it" },
            onNew = { log += "new" },
            onSearch = { log += "search:$it" },
            onClearSearch = { log += "clear" },
            onRetry = { log += "retry" },
        )

    private fun show(state: RecordListUiState) =
        rule.setContent {
            ZanaTheme {
                RecordListScreen(state, title = "Things", signedInAs = "alice", actions = actions, animated = false)
            }
        }

    private val rows =
        listOf(
            RecordRow(
                "r1",
                "First",
                listOf(RecordFact("Colour", Shown.Text("Red")), RecordFact("Active", Shown.YesNo(true))),
            ),
            RecordRow("r2", "Second", listOf(RecordFact("Colour", Shown.Empty))),
        )

    @Test fun tappingARowOpensItsRecord() {
        show(RecordListUiState("Thing", ListBody.Rows, rows))
        rule.onNodeWithText("Second").performClick()
        assertEquals(listOf("open:r2"), log)
    }

    @Test fun factsReadYesNoAndADashForNothing() {
        show(RecordListUiState("Thing", ListBody.Rows, rows))
        rule.onNodeWithText("Yes").assertExists()
        rule.onNodeWithText("—").assertExists()
    }

    @Test fun typingInTheSearchBoxReportsTheText() {
        show(RecordListUiState("Thing", ListBody.Rows, rows))
        rule.onNode(hasSetTextAction()).performTextInput("ab")
        assertEquals(listOf("search:ab"), log)
    }

    @Test fun emptyOffersNewOnlyWhenTheTypeAllowsIt() {
        show(RecordListUiState("Thing", ListBody.Empty, canCreate = true))
        rule.onNodeWithText("New").performClick()
        assertEquals(listOf("new"), log)
    }

    @Test fun emptyWithoutCreateOffersCheckAgain() {
        show(RecordListUiState("Thing", ListBody.Empty, canCreate = false))
        rule.onAllNodesWithText("New").assertCountEquals(0)
        rule.onNodeWithText("Check again").performClick()
        assertEquals(listOf("retry"), log)
    }

    @Test fun noResultsNamesTheSearchAndClearsIt() {
        show(RecordListUiState("Thing", ListBody.NoResults, search = "zzz"))
        rule.onNode(hasText("No results for “zzz”")).assertExists()
        rule.onAllNodesWithText("Clear search")[0].performClick()
        assertEquals(listOf("clear"), log)
    }

    @Test fun offlineHasTryAgain() {
        show(RecordListUiState("Thing", ListBody.Offline))
        rule.onNodeWithText("Try again").performClick()
        assertEquals(listOf("retry"), log)
    }

    @Test fun refusedSaysWhoIsSignedIn() {
        show(RecordListUiState("Thing", ListBody.Refused))
        rule.onNode(hasText("You’re signed in as alice", substring = true)).assertExists()
    }
}
