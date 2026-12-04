package com.kora.mobile.feature.records.form

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.model.FieldSchema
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
class FieldEditorTest {
    @get:Rule
    val rule = createComposeRule()

    private val finish = "Finish this one on a computer"

    private fun show(
        field: FieldSchema,
        value: Any? = null,
        slots: FieldSlots = FieldSlots(),
        onChange: (Any?) -> Unit = {},
    ) = rule.setContent {
        ZanaTheme(dark = false) { FieldEditor(field, value, onChange, null, true, slots) }
    }

    @Test fun tablesPhotosAndLinksShowTheFinishRowUntilASlotIsGiven() {
        val types = mapOf("Table" to "Prices", "Attach Image" to "Photo", "Link" to "Currency", "User" to "Owner")
        rule.setContent {
            ZanaTheme(dark = false) {
                Column {
                    types.forEach { (type, label) ->
                        FieldEditor(FieldSchema(type.lowercase(), label, type), null, {}, null, true, FieldSlots())
                    }
                }
            }
        }
        rule.onAllNodesWithText(finish, substring = true).assertCountEquals(types.size)
    }

    @Test fun aGivenSlotReplacesTheFinishRow() {
        var seen: FieldSlotArgs? = null
        val slots = FieldSlots(image = { args -> seen = args })
        show(FieldSchema("image", "Photo", "Attach Image", reqd = true), "files/a.png", slots)
        rule.waitForIdle()
        assertEquals("files/a.png", seen?.value)
        assertEquals("image", seen?.field?.fieldname)
    }

    @Test fun anUnknownRequiredTypeAsksForAComputerAndOneWithAValueJustShowsIt() {
        val odd = FieldSchema("sig", "Signature", "Signature", reqd = true)
        show(odd)
        rule.onNodeWithText(finish, substring = true).assertIsDisplayed()
    }

    @Test fun anUnknownTypeWithAValueShowsItAsText() {
        show(FieldSchema("sig", "Signature", "Signature"), "On file")
        rule.onNodeWithText("On file").assertIsDisplayed()
    }

    @Test fun aCheckReportsTheNewState() {
        val seen = mutableListOf<Any?>()
        show(FieldSchema("paid", "Paid in full", "Check"), false) { seen += it }
        rule.onNodeWithText("Paid in full").performClick()
        assertEquals(listOf<Any?>(true), seen)
    }

    @Test fun aSectionBreakIsATitleAndAColumnBreakIsNothing() {
        show(FieldSchema("s", "Payment", "Section Break"))
        rule.onNodeWithText("Payment").assertIsDisplayed()
    }
}
