package com.kora.mobile.design.components

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaChipTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun toggleChipIsAtLeast48DpToTouchAndReportsItsState() {
        var clicks = 0
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaChip(label = "Owes", selected = true, onClick = { clicks++ }, count = "3")
            }
        }
        rule
            .onNode(hasClickAction())
            .assertTouchHeightIsEqualTo(ZanaSize.touch)
            .assertWidthIsAtLeast(ZanaSize.touch)
            .assertIsSelected()
            .performClick()
        rule.waitForIdle()
        assertEquals("clicks", 1, clicks)
    }

    @Test
    fun unselectedToggleChipIsOff() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaChip(label = "Wholesale", selected = false, onClick = {})
            }
        }
        rule.onNode(hasClickAction()).assertIsNotSelected()
    }

    @Test
    fun removeButtonIsAtLeast48DpAndNamedForTalkBack() {
        var removed = 0
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaRemovableChip(
                    label = "Owes is more than KES 1,000",
                    removeLabel = "Remove filter Owes is more than KES 1,000",
                    onRemove = { removed++ },
                )
            }
        }
        rule
            .onNodeWithContentDescription("Remove filter Owes is more than KES 1,000")
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        rule.waitForIdle()
        assertEquals("removals", 1, removed)
    }
}
