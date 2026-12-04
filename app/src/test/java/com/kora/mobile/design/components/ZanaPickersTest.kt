package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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

/** Roles, labels, state and 48 dp targets of the select, radio group and combobox, and what they report. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaPickersTest {
    @get:Rule
    val rule = createComposeRule()

    private val minTarget = 48.dp
    private val dropdown = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)

    @Test
    fun selectIsOneDropdownNodeWithLabelAndValueAndOpensItsMenu() {
        var picked: String? = null
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaSelect(Roles, "cashier", { picked = it }, "Role", Texts, hint = "What they can do")
            }
        }
        rule
            .onNode(dropdown)
            .assert(hasText("Role"))
            .assert(hasText("What they can do"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Cashier"))
            .assertHeightIsAtLeast(minTarget)
            .performClick()
        rule.onNodeWithText("Owner").assertHeightIsAtLeast(minTarget).performClick()
        rule.runOnIdle { assertEquals("owner", picked) }
    }

    @Test
    fun emptySelectSpeaksItsPlaceholderAndAnErrorIsExposed() {
        rule.setContent {
            ZanaTheme(dark = true) {
                ZanaSelect(Roles, null, {}, "Role", Texts, placeholder = "Choose a role", error = "Choose a role.")
            }
        }
        rule
            .onNode(dropdown)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Choose a role"))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
    }

    @Test
    fun disabledSelectIsDisabled() {
        rule.setContent { ZanaTheme(dark = false) { ZanaSelect(Roles, "owner", {}, "Role", Texts, enabled = false) } }
        rule.onNode(dropdown).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
    }

    @Test
    fun longSelectListFiltersByTypingAndPicks() {
        var picked: String? = null
        rule.setContent {
            ZanaTheme(dark = false) {
                Column { SelectListBody(Cities, "c0", Texts) { picked = it } }
            }
        }
        rule.onAllNodes(isSelectable()).assertCountEquals(Cities.size)
        rule.onNodeWithText("Nairobi").assertIsSelected().assertHeightIsAtLeast(minTarget)
        rule.onNode(hasSetTextAction()).performTextInput("kis")
        rule.onAllNodes(isSelectable()).assertCountEquals(1)
        rule.onNodeWithText("Kisumu").performClick()
        rule.runOnIdle { assertEquals("c2", picked) }
    }

    @Test
    fun longSelectListSaysWhenNothingMatches() {
        rule.setContent { ZanaTheme(dark = false) { Column { SelectListBody(Cities, null, Texts) {} } } }
        rule.onNode(hasSetTextAction()).performTextInput("zzz")
        rule.onNodeWithText("Nothing matches").assertExists()
    }

    @Test
    fun radioRowsAreRadioButtonsWithSelectedStateAndBigTargets() {
        var picked: String? = null
        rule.setContent {
            ZanaTheme(dark = false) { ZanaRadioGroup("Duplicates", Duplicates, "skip", { picked = it }) }
        }
        rule.onNodeWithText("Duplicates").assertExists()
        rule.onAllNodes(isSelectable()).assertCountEquals(2)
        rule
            .onNodeWithText("Skip the row")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsSelected()
            .assertHeightIsAtLeast(minTarget)
        rule.onNodeWithText("Update the customer").assertHeightIsAtLeast(minTarget).performClick()
        rule.runOnIdle { assertEquals("update", picked) }
    }

    @Test
    fun radioErrorIsShown() {
        rule.setContent {
            ZanaTheme(dark = false) { ZanaRadioGroup("Paid by", Duplicates, null, {}, error = "Choose one.") }
        }
        rule.onNodeWithText("Choose one.").assertExists()
    }

    @Test
    fun comboboxFieldIsOneDropdownNodeNamedByLabelWithTheRecordAsState() {
        rule.setContent {
            ZanaTheme(dark = false) { ZanaCombobox(People, People[1], {}, "", {}, "Customer", ComboTexts) }
        }
        rule
            .onNode(dropdown)
            .assert(hasText("Customer"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Peter Mwangi"))
            .assertHeightIsAtLeast(minTarget)
    }

    @Test
    fun comboboxResultsMarkThePickedRowAndReportThePick() {
        var picked: ZanaComboboxItem? = null
        rule.setContent {
            ZanaTheme(dark = false) {
                Column { ComboboxBody(People, "p1", "", {}, ComboTexts, null) { picked = it } }
            }
        }
        rule.onAllNodes(isSelectable()).assertCountEquals(People.size)
        rule.onNodeWithText("Grace Wanjiku", substring = true).assertIsSelected().assertHeightIsAtLeast(minTarget)
        rule.onNodeWithText("C-0107", substring = true).assertExists()
        rule.onNodeWithText("Anne Njeri", substring = true).performClick()
        rule.runOnIdle { assertEquals("p3", picked?.id) }
    }

    @Test
    fun comboboxAddNewRowReplacesNoMatchAndIsATarget() {
        var added = 0
        val add = ZanaComboboxAddNew("Add \"Jo\" as a new customer") { added++ }
        rule.setContent {
            ZanaTheme(dark = false) {
                Column { ComboboxBody(emptyList(), null, "Jo", {}, ComboTexts, add) {} }
            }
        }
        rule.onNodeWithText("No customer matches").assertDoesNotExist()
        rule
            .onNodeWithText("Add \"Jo\" as a new customer")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHeightIsAtLeast(minTarget)
            .performClick()
        rule.runOnIdle { assertEquals(1, added) }
    }

    @Test
    fun comboboxWithoutAddNewSaysNoMatch() {
        rule.setContent {
            ZanaTheme(dark = false) { Column { ComboboxBody(emptyList(), null, "x", {}, ComboTexts, null) {} } }
        }
        rule.onNodeWithText("No customer matches").assertExists()
    }
}
