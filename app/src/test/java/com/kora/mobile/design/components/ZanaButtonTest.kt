package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaDarkColors
import com.kora.mobile.design.theme.ZanaLightColors
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaButtonTest {
    @get:Rule
    val rule = createComposeRule()

    private val hasButtonRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    @Test
    fun everyVariantIsAButtonWithItsLabelAndAtLeast48dp() {
        rule.setContent {
            ZanaTheme {
                Column {
                    for (variant in ZanaButtonVariant.entries) {
                        ZanaButton("Go ${variant.name}", onClick = {}, variant = variant)
                    }
                }
            }
        }
        for (variant in ZanaButtonVariant.entries) {
            rule
                .onNode(hasButtonRole and hasText("Go ${variant.name}"))
                .assertHasClickAction()
                .assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun pressCallsOnClick() {
        var clicks = 0
        rule.setContent { ZanaTheme { ZanaButton("Save changes", onClick = { clicks++ }) } }
        rule.onNodeWithText("Save changes").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun busyButtonIgnoresPressesShowsBusyLabelAndStaysEnabled() {
        var clicks = 0
        rule.setContent {
            StaticSpinnerTheme {
                ZanaButton("Save changes", onClick = { clicks++ }, busy = true, busyLabel = "Saving...")
            }
        }
        val node = rule.onNodeWithText("Saving...")
        node.performClick()
        assertEquals(0, clicks)
        node.assertHasClickAction()
        val config = node.fetchSemanticsNode().config
        assertEquals("Saving...", config[SemanticsProperties.StateDescription])
        assertEquals(false, config.contains(SemanticsProperties.Disabled))
        rule.onAllNodesWithText("Save changes").assertCountEquals(0)
    }

    @Test
    fun idleButtonHasNoBusyState() {
        rule.setContent { ZanaTheme { ZanaButton("Save changes", onClick = {}) } }
        val config = rule.onNodeWithText("Save changes").fetchSemanticsNode().config
        assertEquals(false, config.contains(SemanticsProperties.StateDescription))
    }

    @Composable
    private fun StaticSpinnerTheme(content: @Composable () -> Unit) {
        ZanaTheme { CompositionLocalProvider(LocalStaticSpinner provides true, content = content) }
    }

    private fun widthOf(text: String): Int {
        val node = rule.onNodeWithText(text).fetchSemanticsNode()
        return node.size.width
    }

    @Test
    fun busyButtonKeepsTheWidthOfTheIdleOne() {
        var busy by mutableStateOf(false)
        rule.setContent {
            StaticSpinnerTheme {
                ZanaButton("Save changes", onClick = {}, busy = busy, busyLabel = "Saving...")
            }
        }
        val idle = widthOf("Save changes")
        busy = true
        rule.waitForIdle()
        val working = widthOf("Saving...")
        assertEquals(idle, working)
    }

    @Test
    fun iconButtonIs48dpAndNamedByItsDescription() {
        var clicks = 0
        val name = "Notifications, 3 unread"
        rule.setContent {
            ZanaTheme {
                ZanaIconButton(Icons.Outlined.Notifications, name, onClick = { clicks++ }, unread = true)
            }
        }
        rule
            .onNodeWithContentDescription(name)
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, clicks)
        rule.onNode(hasContentDescription(name) and hasButtonRole).assertExists()
    }

    @Test
    fun variantsUseTheTokenColours() {
        for (c in listOf(ZanaLightColors, ZanaDarkColors)) {
            val primary = ZanaButtonDefaults.colors(ZanaButtonVariant.Primary, c)
            assertEquals(c.action, primary.containerColor)
            assertEquals(c.paper, primary.contentColor)
            val busy = ZanaButtonDefaults.colors(ZanaButtonVariant.Primary, c, busy = true)
            assertEquals(c.actionBusy, busy.containerColor)
            assertEquals(c.paper, ZanaButtonDefaults.colors(ZanaButtonVariant.Secondary, c).containerColor)
            assertEquals(c.red, ZanaButtonDefaults.colors(ZanaButtonVariant.DangerQuiet, c).contentColor)
            assertEquals(c.red, ZanaButtonDefaults.colors(ZanaButtonVariant.Danger, c).containerColor)
            assertNotNull(ZanaButtonDefaults.border(ZanaButtonVariant.Secondary, c))
            assertNotNull(ZanaButtonDefaults.border(ZanaButtonVariant.DangerQuiet, c))
            assertNull(ZanaButtonDefaults.border(ZanaButtonVariant.Primary, c))
        }
    }
}
