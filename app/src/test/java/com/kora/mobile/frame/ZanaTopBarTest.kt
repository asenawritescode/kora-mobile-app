package com.kora.mobile.frame

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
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
class ZanaTopBarTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun rootPageHasNoUpButton() {
        rule.setContent {
            ZanaTheme {
                ZanaTopBar(title = "Customers", onBack = null)
            }
        }
        rule.onAllNodesWithContentDescription("Back").assertCountEquals(0)
    }

    @Test
    fun pushedPageUpButtonCallsBackOnce() {
        var backs = 0
        rule.setContent {
            ZanaTheme {
                ZanaTopBar(title = "Peter Kariuki", onBack = { backs++ })
            }
        }
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }
}
