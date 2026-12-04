package com.kora.mobile.design.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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

/** Touch targets (48 dp), TalkBack names and behaviour of the sheet, dialog and menu. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaOverlaysSemanticsTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val minTarget = 48.dp

    @Test
    fun sheetPanelNamesItselfAndKeepsTargetsBig() {
        var closed = 0
        var acted = 0
        rule.setContent {
            ZanaTheme {
                ZanaSheetPanel(
                    title = "Filter customers",
                    closeLabel = "Close filter",
                    onClose = { closed++ },
                    action = ZanaSheetAction("Show 3 customers", onClick = { acted++ }),
                ) { Text("Body") }
            }
        }
        val pane = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Filter customers")
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)).assert(pane)
        val close = rule.onNodeWithContentDescription("Close filter")
        close.assertHeightIsAtLeast(minTarget).assertWidthIsAtLeast(minTarget)
        close.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        close.performClick()
        val action = rule.onNodeWithText("Show 3 customers")
        action.assertHeightIsAtLeast(minTarget).assertIsEnabled()
        action.performClick()
        assertEquals(1 to 1, closed to acted)
    }

    @Test
    fun disabledSheetActionIsReportedDisabled() {
        rule.setContent {
            ZanaTheme {
                ZanaSheetPanel("T", "Close", {}, action = ZanaSheetAction("Go", {}, enabled = false)) { Text("Body") }
            }
        }
        rule.onNodeWithText("Go").assertIsNotEnabled()
    }

    @Test
    fun dialogButtonsNameTheActionAndMeetTargets() {
        var confirmed = 0
        var dismissed = 0
        rule.setContent {
            ZanaTheme {
                ZanaDialog(
                    title = "Delete 3 customers?",
                    text = "Their 41 sales stay.",
                    confirmLabel = "Delete 3 customers",
                    dismissLabel = "Cancel",
                    onConfirm = { confirmed++ },
                    onDismiss = { dismissed++ },
                    destructive = true,
                )
            }
        }
        rule.onNodeWithText("Delete 3 customers?").assertExists()
        rule.onNodeWithText("Their 41 sales stay.").assertExists()
        val confirm = rule.onNode(hasText("Delete 3 customers") and hasClickAction())
        confirm.assertHeightIsAtLeast(minTarget).assertWidthIsAtLeast(minTarget)
        rule.onNode(hasText("Cancel") and hasClickAction()).assertHeightIsAtLeast(minTarget).performClick()
        confirm.performClick()
        assertEquals(1 to 1, confirmed to dismissed)
    }

    @Test
    fun menuRowsAreTallEnoughAndCloseAfterPicking() {
        var picked = 0
        var dismissed = 0
        rule.setContent {
            ZanaTheme {
                Box {
                    ZanaMenu(
                        expanded = true,
                        onDismiss = { dismissed++ },
                        entries =
                            listOf(
                                ZanaMenuItem("Your profile", onClick = { picked++ }, icon = Icons.Filled.Person),
                                ZanaMenuDivider,
                                ZanaMenuItem("Sign out", onClick = {}, destructive = true),
                                ZanaMenuItem("Archive", onClick = {}, enabled = false),
                            ),
                    )
                }
            }
        }
        for (label in listOf("Your profile", "Sign out", "Archive")) {
            rule.onNode(hasText(label) and hasClickAction()).assertHeightIsAtLeast(minTarget)
        }
        rule.onNode(hasText("Archive") and hasClickAction()).assertIsNotEnabled()
        rule.onNode(hasText("Your profile") and hasClickAction()).performClick()
        assertEquals(1 to 1, picked to dismissed)
    }

    @Test
    fun menuIconsAreDecorative() {
        rule.setContent {
            ZanaTheme {
                Box { ZanaMenu(true, {}, listOf(ZanaMenuItem("Your profile", {}, icon = Icons.Filled.Person))) }
            }
        }
        rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)).assertCountEquals(0)
    }
}
