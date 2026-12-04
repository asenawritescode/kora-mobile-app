package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaSelectionControlsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun checkboxHasRoleMixedStateAndA48dpTarget() {
        var taps = 0
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaCheckbox(ToggleableState.Indeterminate, "Select all", onClick = { taps++ })
            }
        }
        val node = rule.onNodeWithText("Select all")
        node
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate))
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        rule.runOnIdle { check(taps == 1) { "tap reported $taps times" } }
    }

    @Test
    fun switchHasRoleStateAndA48dpTarget() {
        var value = false
        rule.setContent {
            ZanaTheme(dark = true) {
                ZanaSwitch(checked = value, label = "Quiet hours", onCheckedChange = { value = it })
            }
        }
        val node = rule.onNodeWithText("Quiet hours")
        node
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        rule.runOnIdle { check(value) { "switch did not turn on" } }
    }

    @Test
    fun segmentsAreSelectableAndA48dpTall() {
        var picked = -1
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaSegmented(listOf("Light", "Dark", "System"), selectedIndex = 0, onSelect = { picked = it })
            }
        }
        rule.onAllNodes(isSelectable()).assertCountEquals(3)
        rule.onNodeWithText("Light").assertIsSelected().assertHeightIsAtLeast(48.dp)
        rule.onNodeWithText("System").performClick()
        rule.runOnIdle { check(picked == 2) { "picked $picked" } }
    }

    @Test
    fun choiceCardIsARadioWithSelectedStateAndA48dpTarget() {
        var chosen = ""
        rule.setContent {
            ZanaTheme(dark = false) {
                Column(modifier = Modifier.selectableGroup()) {
                    ZanaChoiceCard(
                        title = "Import a file",
                        description = "Bring in a spreadsheet",
                        selected = true,
                        onSelect = { chosen = "a" },
                    )
                    ZanaChoiceCard("Start empty", "Add one by one", selected = false, onSelect = { chosen = "b" })
                }
            }
        }
        val node = rule.onNodeWithText("Import a file")
        node
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)
        rule.onNodeWithText("Start empty").performClick()
        rule.runOnIdle { check(chosen == "b") { "chosen $chosen" } }
    }
}
