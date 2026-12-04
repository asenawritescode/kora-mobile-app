package com.kora.mobile.feature.records.form

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.components.ZanaSnackbarHost
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The control as a person uses it: remove a card, see the toast, undo; and the row form shows each problem. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ChildRowsTest {
    @get:Rule
    val rule = createComposeRule()

    private val parent = ChildRowFixtures.type("b/schema.json")
    private val child = ChildRowFixtures.type("b/child-schema.json")
    private val table = parent.fields.first { it.fieldtype == "Table" }

    @Test
    fun removeShowsAnUndoToastAndUndoPutsTheRowBack() {
        val toasts = ZanaSnackbarState()
        var current = ChildRowFixtures.priceRows()
        val seen = mutableListOf<Int>()
        rule.setContent {
            ZanaTheme {
                var rows by remember { mutableStateOf(current) }
                Column {
                    ChildRows(
                        tableField = table,
                        childType = child,
                        rows = rows,
                        onRowsChange = {
                            rows = it
                            current = it
                            seen += it.size
                        },
                        editor = testFieldEditor,
                        toasts = toasts,
                    )
                    ZanaSnackbarHost(toasts)
                }
            }
        }
        rule.onNodeWithText("CURR-0001").assertExists()
        rule.onNodeWithContentDescription("Remove CURR-0001").performClick()
        rule.onNodeWithText("Row removed.").assertExists()
        rule.onNodeWithText("Nothing added yet.").assertExists()
        rule.onNodeWithText("Undo").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("CURR-0001").assertExists()
        assertEquals(listOf(0, 1), seen)
    }

    @Test
    fun rowFormShowsOneEditorPerVisibleFieldWithItsProblem() {
        rule.setContent {
            ZanaTheme {
                ChildRowForm(
                    childType = child,
                    row = ChildRowFixtures.priceRows().single(),
                    problems = mapOf("price" to "Fill this in."),
                    editor = testFieldEditor,
                    onChange = { _, _ -> },
                )
            }
        }
        assertTrue(rule.onAllNodesWithText("Fill this in.").fetchSemanticsNodes().isNotEmpty())
        for (field in child.fields) {
            val found = rule.onAllNodesWithText(field.label, substring = true).fetchSemanticsNodes()
            assertTrue(field.label, found.isNotEmpty())
        }
    }
}
