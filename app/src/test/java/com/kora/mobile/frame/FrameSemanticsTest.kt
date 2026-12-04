package com.kora.mobile.frame

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FrameSemanticsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun signInButtonIsATouchTargetThatSignsIn() {
        var signedIn = 0
        rule.setContent {
            ZanaTheme(dark = false) {
                SignedOutPage(title = "Out", text = "Kept.", actionLabel = "Sign in again", onSignIn = { signedIn++ })
            }
        }
        val button = rule.onNodeWithText("Sign in again")
        button.assertHasClickAction()
        button.assertHeightIsAtLeast(48.dp)
        button.performClick()
        rule.waitForIdle()
        assertEquals(1, signedIn)
    }

    @Test
    fun sessionEndedIsAPaneTitledAndTakesFocus() {
        rule.setContent {
            ZanaTheme(dark = false) {
                SessionEnded(
                    kicker = "Session ended",
                    title = "Sign in",
                    text = "Kept.",
                    actionLabel = "Sign in again",
                    onSignIn = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Session ended")).assertExists()
        rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Focused, true)).assertExists()
        rule.onNodeWithText("Sign in again").assertHeightIsAtLeast(48.dp)
    }
}
