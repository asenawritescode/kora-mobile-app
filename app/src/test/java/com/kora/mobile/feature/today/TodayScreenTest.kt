package com.kora.mobile.feature.today

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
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
class TodayScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val log = mutableListOf<String>()

    private val actions =
        TodayActions(
            onOpenPage = { log += "page:${it.label}" },
            onOpenRequest = { log += "request:${it.id}" },
            onOpenApp = { log += "app:${it.label}" },
            onRetryAttention = { log += "retry-attention" },
            onRetryPages = { log += "retry-pages" },
            onRefresh = { log += "refresh" },
        )

    private fun show(state: TodayUiState) =
        rule.setContent { ZanaTheme { TodayScreen(state, actions, animated = false) } }

    @Test fun namedWelcomeAndAllThreeSections() {
        show(TodayFixtures.till)
        rule.onNodeWithText("Welcome, Amina Otieno").assertExists()
        rule.onNodeWithText("Needs your attention").assertExists()
        rule.onNodeWithText("Quick actions").assertExists()
        rule.onNodeWithText("Apps").assertExists()
        rule.onNodeWithText("2").assertExists()
    }

    @Test fun noNameIsAPlainWelcome() {
        show(TodayFixtures.noTill)
        rule.onNodeWithText("Welcome").assertExists()
        rule.onAllNodesWithText("Welcome,", substring = true).assertCountEquals(0)
    }

    @Test fun hiddenSectionsAreNotDrawn() {
        show(TodayFixtures.noTill)
        rule.onAllNodesWithText("Needs your attention").assertCountEquals(0)
        rule.onNodeWithText("Quick actions").assertExists()
        rule.onNodeWithText("Gadgets").assertExists()
        rule.onAllNodesWithText("Counter").assertCountEquals(0)
    }

    @Test fun emptyWorkspaceDrawsOneEmptyStateAndNoSection() {
        show(TodayFixtures.emptyWorkspace)
        rule.onNodeWithText("Nothing here yet").assertExists()
        rule.onAllNodesWithText("Quick actions").assertCountEquals(0)
        rule.onAllNodesWithText("Apps").assertCountEquals(0)
        rule.onAllNodesWithText("Needs your attention").assertCountEquals(0)
        rule.onNodeWithText("Check again").performClick()
        assertEquals(listOf("refresh"), log)
    }

    @Test fun aFailedPagesReadShowsOneAlertNotTwo() {
        show(TodayFixtures.pagesFailed)
        rule.onAllNodesWithText("We could not load your pages.", substring = true).assertCountEquals(1)
        rule.onAllNodesWithText("Retry").assertCountEquals(1)
        rule.onAllNodesWithText("Quick actions").assertCountEquals(0)
        rule.onAllNodesWithText("Apps").assertCountEquals(0)
        rule.onNodeWithText("Retry").performClick()
        assertEquals(listOf("retry-pages"), log)
    }

    @Test fun failedRequestsKeepTheRestOfThePage() {
        show(TodayFixtures.attentionFailed)
        rule.onAllNodesWithText("We could not load your requests.", substring = true).assertCountEquals(1)
        rule.onNodeWithText("Quick actions").assertExists()
        rule.onNodeWithText("Retry").performClick()
        assertEquals(listOf("retry-attention"), log)
    }

    @Test fun caughtUpSaysSo() {
        show(TodayFixtures.caughtUp)
        rule.onNodeWithText("You’re all caught up").assertExists()
    }

    @Test fun tapsReachTheirActions() {
        show(TodayFixtures.till)
        rule.onNodeWithText("Approve stock transfer").performClick()
        rule.onNodeWithText("Counter").performClick()
        rule.onNodeWithText("Things").performClick()
        rule.onNodeWithText("Alpha").performClick()
        assertEquals(listOf("request:r1", "page:Counter", "page:Things", "app:Alpha"), log)
    }

    @Test fun rowsAndButtonsAreAtLeast48dp() {
        show(TodayFixtures.till)
        for (label in listOf("Approve stock transfer", "Counter", "Alpha")) {
            rule.onNode(hasText(label) and hasClickAction()).assertHeightIsAtLeast(48.dp)
        }
    }
}
