package com.kora.mobile.feature.records.detail

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.records.Shown
import com.kora.mobile.feature.records.list.RecordFact
import com.kora.mobile.feature.records.list.RecordRow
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
class RecordScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val log = mutableListOf<String>()
    private val actions =
        RecordActions(onEdit = { log += "edit" }, onRetry = { log += "retry" }, onBack = { log += "back" })

    private fun show(state: RecordUiState) =
        rule.setContent { ZanaTheme { RecordScreen(state, signedInAs = "alice", actions = actions, animated = false) } }

    private val loaded =
        RecordUiState(
            body = RecordBody.Loaded,
            typeLabel = "Thing",
            heading = "First thing",
            sections =
                listOf(
                    RecordSection(
                        "Details",
                        listOf(
                            RecordItem.Fact(RecordFact("Colour", Shown.Text("Red"))),
                            RecordItem.Fact(RecordFact("Active", Shown.YesNo(false))),
                            RecordItem.Fact(RecordFact("Photo", Shown.Image("files/2026/a.png"))),
                            RecordItem.Rows("Parts", listOf(RecordRow("c1", "Part one", emptyList()))),
                            RecordItem.Rows("Spares", emptyList()),
                        ),
                    ),
                ),
        )

    @Test fun showsTheHeadingSectionTitleFactsAndRows() {
        show(loaded)
        rule.onNodeWithText("First thing").assertExists()
        rule.onNodeWithText("DETAILS").assertExists()
        rule.onNodeWithText("Red").assertExists()
        rule.onNodeWithText("No").assertExists()
        rule.onNodeWithText("a.png").assertExists()
        rule.onNodeWithText("Part one").assertExists()
        rule.onNodeWithText("No rows.").assertExists()
    }

    @Test fun editIsInTheTopBarOnlyWhenAllowed() {
        show(loaded.copy(canEdit = true))
        rule.onNodeWithContentDescription("Edit").performClick()
        assertEquals(listOf("edit"), log)
    }

    @Test fun noEditButtonWhenNotAllowed() {
        show(loaded)
        rule.onAllNodesWithContentDescription("Edit").assertCountEquals(0)
    }

    @Test fun offlineHasTryAgain() {
        show(RecordUiState(RecordBody.Offline, typeLabel = "Thing"))
        rule.onNodeWithText("Try again").performClick()
        assertEquals(listOf("retry"), log)
    }

    @Test fun notFoundOffersGoBack() {
        show(RecordUiState(RecordBody.NotFound, typeLabel = "Thing"))
        rule.onNodeWithText("Go back").performClick()
        assertEquals(listOf("back"), log)
    }

    @Test fun refusedSaysWhoIsSignedIn() {
        show(RecordUiState(RecordBody.Refused, typeLabel = "Thing"))
        rule.onNode(hasText("You’re signed in as alice", substring = true)).assertExists()
    }
}
