package com.kora.mobile.design.components

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ZanaAlertSemanticsTest {
    @get:Rule
    val rule = createComposeRule()

    private fun liveRegion(mode: LiveRegionMode) = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, mode)

    @Test
    fun newProblemIsAnnouncedAtOnce() {
        rule.setContent { ZanaTheme(dark = false) { ZanaAlert("Failed.", "Try again.", announce = true) } }
        rule.onNodeWithText("Failed. Try again.").assertExists()
        rule.onNode(liveRegion(LiveRegionMode.Assertive)).assertExists()
    }

    @Test
    fun existingStateIsReadPolitely() {
        rule.setContent { ZanaTheme(dark = false) { ZanaAlert("Offline.", "Sales wait.") } }
        rule.onNode(liveRegion(LiveRegionMode.Polite)).assertExists()
    }
}
