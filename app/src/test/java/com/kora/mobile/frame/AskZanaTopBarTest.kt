package com.kora.mobile.frame

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Ask Zana button sits in every top bar the frame provides it to, and in none otherwise. */
@RunWith(RobolectricTestRunner::class)
class AskZanaTopBarTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun theButtonOpensAskZanaWhenTheFrameProvidesIt() {
        var opened = 0
        rule.setContent {
            ZanaTheme {
                CompositionLocalProvider(LocalAskZana provides { opened++ }) {
                    ZanaTopBar(title = "Customers", onBack = {})
                }
            }
        }
        rule.onNodeWithContentDescription("Ask Zana").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun noButtonWhenTheEngineDoesNotOfferTheAssistant() {
        rule.setContent { ZanaTheme { ZanaTopBar(title = "Customers") } }
        rule.onAllNodesWithContentDescription("Ask Zana").assertCountEquals(0)
    }
}
