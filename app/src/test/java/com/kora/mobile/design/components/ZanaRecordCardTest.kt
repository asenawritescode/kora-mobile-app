package com.kora.mobile.design.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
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
class ZanaRecordCardTest {
    @get:Rule
    val rule = createComposeRule()

    @Test fun aCardWithOnClickIsOneButtonOfAtLeast48dpThatClicks() {
        var clicks = 0
        rule.setContent {
            ZanaTheme { ZanaRecordCard("A", emptyList(), onClick = { clicks++ }, modifier = Modifier) }
        }
        rule.onNode(hasClickAction()).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, clicks)
    }

    @Test fun aCardWithNoOnClickIsNotAButton() {
        rule.setContent { ZanaTheme { ZanaRecordCard(title = "Plain", lines = listOf("a" to "b"), onClick = null) } }
        rule.onNodeWithText("Plain").assertExists()
        rule.onNodeWithText("b").assertExists()
        assertEquals(0, rule.onAllClickable())
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllClickable() =
        onAllNodes(hasClickAction()).fetchSemanticsNodes().size
}
