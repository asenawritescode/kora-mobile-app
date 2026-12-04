package com.kora.mobile.feature.askzana

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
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
class AskZanaInsetsTest {
    @get:Rule
    val rule = createComposeRule()

    private val noActions = AskZanaActions({}, {}, {}, {}, {}, {})

    @Test
    fun theHeaderAndCloseButtonSitBelowTheStatusBar() {
        val statusBar = 48.dp
        rule.setContent {
            ZanaTheme {
                AskZanaPanel(
                    AskZanaUiState(load = AskLoad.Ready),
                    noActions,
                    animated = false,
                    topInsets = WindowInsets(top = statusBar),
                )
            }
        }
        val close = rule.onNodeWithContentDescription("Close Ask Zana").getBoundsInRoot()
        val title = rule.onNodeWithText("Ask Zana").getBoundsInRoot()
        assertTrue("close at ${close.top}", close.top >= statusBar)
        assertTrue("title at ${title.top}", title.top >= statusBar)
    }
}
