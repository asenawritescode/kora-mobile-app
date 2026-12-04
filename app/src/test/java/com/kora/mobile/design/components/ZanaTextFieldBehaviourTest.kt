package com.kora.mobile.design.components

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class ZanaTextFieldBehaviourTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun counterLevelsFollowThe90PercentRule() {
        val cases =
            listOf(
                Triple(0, 70, CounterLevel.Normal),
                Triple(62, 70, CounterLevel.Normal),
                Triple(63, 70, CounterLevel.Near),
                Triple(70, 70, CounterLevel.Near),
                Triple(71, 70, CounterLevel.Over),
                Triple(9, 10, CounterLevel.Near),
                Triple(8, 10, CounterLevel.Normal),
            )
        for ((length, max, level) in cases) {
            assertEquals("$length / $max", level, CounterLevel.of(length, max))
        }
    }

    @Test
    fun everyFieldIsAtLeast48DpTall() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaTextField("", {}, "Name")
            }
        }
        rule.onNode(hasSetTextAction()).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun textAreaIsAtLeast48DpTall() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaTextArea("", {}, "Note", minLines = 1)
            }
        }
        rule.onNode(hasSetTextAction()).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun labelAndMarkerAreReadWithTheField() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaTextField("Ada", {}, "Credit limit", marker = ZanaFieldMarker.Required)
            }
        }
        rule.onNode(hasSetTextAction()).assertTextContains("Credit limit (required)", substring = true)
    }

    @Test
    fun errorIsExposedOnTheField() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaTextField("x", {}, "Credit limit", error = "Enter an amount, like 20,000.")
            }
        }
        val message = "Enter an amount, like 20,000."
        rule.onNode(hasSetTextAction()).assertTextContains(message, substring = true)
        rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Error, message)).assertExists()
    }

    @Test
    fun counterIsReadOnlyNearTheLimit() {
        val length = mutableIntStateOf(3)
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaTextField("x".repeat(length.intValue), {}, "Name", maxLength = 70)
            }
        }
        assertFalse(fieldText().any { it.contains("3 / 70") })
        length.intValue = 65
        rule.waitForIdle()
        assertTrue(fieldText().any { it.contains("65 / 70") })
    }

    private fun fieldText(): List<String> {
        val config = rule.onNode(hasSetTextAction()).fetchSemanticsNode().config
        return config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
    }
}
