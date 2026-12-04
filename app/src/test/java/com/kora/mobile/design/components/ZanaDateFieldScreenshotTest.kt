package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.theme.ZanaSpace
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/**
 * Records the date field's states, light and dark. The dialogs are separate windows that the capture cannot
 * reach, so the dialog and time states render the same DatePicker and TimePicker inline, under the field.
 */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaDateFieldScreenshotTest {
    private val texts = ZanaDateTexts("Pick a date", "Pick a time", "OK", "Cancel", "Clear")
    private val due = LocalDate.of(2026, 11, 30)

    @Test
    fun recordsDateFieldStates() {
        captureLightAndDark("date-field__empty") {
            Stack { ZanaDateField(null, {}, "Due date", texts, hint = "When the order is due") }
        }
        captureLightAndDark("date-field__filled") {
            Stack { ZanaDateField(due, {}, "Due date", texts) }
        }
        captureLightAndDark("date-field__error") {
            Stack { ZanaDateField(null, {}, "Due date", texts, required = true, error = "Choose a date.") }
        }
        captureLightAndDark("date-field__dialog") {
            Stack {
                ZanaDateField(due, {}, "Due date", texts)
                InlineDatePicker(due)
            }
        }
        captureLightAndDark("date-field__time") {
            Stack {
                ZanaDateField(due, {}, "Due", texts, withTime = true, time = LocalTime.of(16, 40), onTimeChange = {})
                InlineTimePicker(LocalTime.of(16, 40))
            }
        }
        assertRecorded(
            "date-field__empty",
            "date-field__filled",
            "date-field__error",
            "date-field__dialog",
            "date-field__time",
        )
    }

    @Composable
    private fun Stack(content: @Composable () -> Unit) {
        Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) { content() }
    }

    @Composable
    private fun InlineDatePicker(day: LocalDate) {
        Box(Modifier.fillMaxWidth()) {
            DatePicker(state = rememberDatePickerState(initialSelectedDateMillis = day.toPickerMillis()))
        }
    }

    @Composable
    private fun InlineTimePicker(time: LocalTime) {
        Box(Modifier.fillMaxWidth()) {
            TimePicker(
                state = rememberTimePickerState(time.hour, time.minute, is24Hour = true),
                modifier = Modifier,
            )
        }
    }

    private fun assertRecorded(vararg names: String) {
        for (name in names) {
            for (theme in listOf("light", "dark")) {
                assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
            }
        }
    }
}
