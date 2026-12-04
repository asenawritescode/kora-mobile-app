package com.kora.mobile.design.components

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

/** Words, picker millis and the field's one-node semantics; the dialogs are opened and confirmed or cancelled. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaDateFieldTest {
    @get:Rule
    val rule = createComposeRule()

    private val texts = ZanaDateTexts("Pick a date", "Pick a time", "OK", "Cancel", "Clear")
    private val dropdown = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)

    @Test
    fun datesReadInWordsAndTheFieldAddsTheTimeOnlyWhenAsked() {
        val day = LocalDate.of(2026, 11, 30)
        val cases =
            listOf(
                Triple(day, null, false) to "Mon 30 Nov 2026",
                Triple(day, LocalTime.of(16, 40), true) to "Mon 30 Nov 2026, 16:40",
                Triple(day, LocalTime.of(16, 40), false) to "Mon 30 Nov 2026",
                Triple(null, LocalTime.of(8, 5), true) to "",
            )
        for ((input, expected) in cases) {
            val (date, time, withTime) = input
            assertEquals(expected, dateFieldText(date, time, withTime))
        }
        assertEquals("Mon 30 Nov 2026", LocalDate.of(2026, 11, 30).inWords(Locale.ENGLISH))
    }

    @Test
    fun pickerMillisRoundTripOnUtcMidnight() {
        val cases = listOf(LocalDate.of(1970, 1, 1), LocalDate.of(2026, 11, 30), LocalDate.of(2028, 2, 29))
        for (date in cases) {
            assertEquals(date, date.toPickerMillis().toPickedDate())
        }
        assertEquals(0L, LocalDate.of(1970, 1, 1).toPickerMillis())
    }

    @Test
    fun fieldIsOneDropdownNodeWithItsMarkerAndATouchTarget() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaDateField(LocalDate.of(2026, 11, 30), {}, "Due date", texts)
            }
        }
        rule
            .onNode(dropdown)
            .assert(hasText("Due date (optional)"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Mon 30 Nov 2026"))
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun requiredFieldSaysSoAndHasNoClearAction() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaDateField(LocalDate.of(2026, 11, 30), {}, "Due date", texts, required = true)
            }
        }
        rule.onNode(dropdown).assert(hasText("Due date (required)"))
        rule.onAllNodesWithText("Clear").assertCountEquals(0)
    }

    @Test
    fun optionalFilledFieldClearsItsValueAndTime() {
        var date: LocalDate? = LocalDate.of(2026, 11, 30)
        var time: LocalTime? = LocalTime.of(16, 40)
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaDateField(
                    value = date,
                    onValueChange = { date = it },
                    label = "Due",
                    texts = texts,
                    withTime = true,
                    time = time,
                    onTimeChange = { time = it },
                )
            }
        }
        rule.onNodeWithText("Clear").performClick()
        rule.runOnIdle {
            assertEquals(null, date)
            assertEquals(null, time)
        }
    }

    @Test
    fun cancellingTheDateDialogChangesNothing() {
        var picked: LocalDate? = LocalDate.of(2026, 11, 30)
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaDateField(picked, { picked = it }, "Due date", texts)
            }
        }
        rule.onNode(dropdown).performClick()
        rule.onNodeWithText("Cancel").performClick()
        rule.runOnIdle { assertEquals(LocalDate.of(2026, 11, 30), picked) }
    }

    @Test
    fun confirmingWithTimeOpensTheTimeDialogAndReportsThePickedTime() {
        var picked: LocalDate? = LocalDate.of(2026, 11, 30)
        var time: LocalTime? = null
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaDateField(
                    value = picked,
                    onValueChange = { picked = it },
                    label = "Due",
                    texts = texts,
                    withTime = true,
                    time = time,
                    onTimeChange = { time = it },
                )
            }
        }
        rule.onNode(dropdown).performClick()
        rule.onNodeWithText("OK").performClick()
        rule.onAllNodesWithText("Pick a time").assertCountEquals(1)
        rule.onNodeWithText("OK").performClick()
        rule.runOnIdle { assertEquals(LocalTime.MIDNIGHT, time) }
    }
}
