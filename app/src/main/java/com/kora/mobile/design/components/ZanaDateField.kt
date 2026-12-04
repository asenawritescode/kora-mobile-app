package com.kora.mobile.design.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val wordsDate = DateTimeFormatter.ofPattern("EEE d MMM yyyy")
private val clock24 = DateTimeFormatter.ofPattern("HH:mm")

/** "Mon 30 Nov 2026", the way the date-picker spec shows dates. */
internal fun LocalDate.inWords(locale: Locale = Locale.getDefault()): String = format(wordsDate.withLocale(locale))

/** What the field shows: the date in words, and "HH:mm" after it when the field takes a time too. */
internal fun dateFieldText(
    date: LocalDate?,
    time: LocalTime?,
    withTime: Boolean,
): String {
    val day = date?.inWords().orEmpty()
    return if (withTime && time != null && day.isNotEmpty()) "$day, ${time.format(clock24)}" else day
}

/** The date-picker works in UTC midnights: a date is its start of day in UTC, in epoch milliseconds. */
internal fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun Long.toPickedDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/**
 * A date (and, with [withTime], a time) chosen from a calendar. It looks like [ZanaTextField] and opens a Material
 * date dialog on tap; with [withTime] the time dialog follows the date. Optional fields have a clear action.
 * [required] false shows "(optional)", true shows "(required)". [time] is only read when [withTime] is set.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZanaDateField(
    value: LocalDate?,
    onValueChange: (LocalDate?) -> Unit,
    label: String,
    texts: ZanaDateTexts,
    modifier: Modifier = Modifier,
    required: Boolean = false,
    hint: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    withTime: Boolean = false,
    time: LocalTime? = null,
    onTimeChange: (LocalTime?) -> Unit = {},
) {
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    val marker = if (required) ZanaFieldMarker.Required else ZanaFieldMarker.Optional
    val spec = FieldSpec(label, marker, hint, error, maxLength = null, length = 0)
    val shownTime = time ?: LocalTime.MIDNIGHT
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
        ZanaPickerField(
            spec = spec,
            display =
                PickerDisplay(
                    valueText = dateFieldText(value, time, withTime),
                    placeholder = null,
                    enabled = enabled,
                    icon = Icons.Outlined.DateRange,
                ),
            modifier = Modifier,
            trigger = { source -> Modifier.opensSheet(source) { pickingDate = true } },
        )
        if (!required && enabled && value != null) {
            TextButton(
                onClick = {
                    onValueChange(null)
                    onTimeChange(null)
                },
                modifier = Modifier.align(Alignment.End).heightIn(min = ZanaSize.touch),
            ) {
                Text(texts.clear, color = ZanaTheme.colors.ink)
            }
        }
    }
    if (pickingDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = value?.toPickerMillis())
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickingDate = false
                    state.selectedDateMillis?.let {
                        onValueChange(it.toPickedDate())
                        if (withTime) pickingTime = true
                    }
                }) { Text(texts.confirm) }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text(texts.cancel) } },
        ) {
            DatePicker(state = state)
        }
    }
    if (pickingTime) {
        val state =
            rememberTimePickerState(initialHour = shownTime.hour, initialMinute = shownTime.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text(texts.timePickTitle) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    pickingTime = false
                    onTimeChange(LocalTime.of(state.hour, state.minute))
                }) { Text(texts.confirm) }
            },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text(texts.cancel) } },
        )
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ZanaDateFieldPreview() {
    ZanaTheme(dark = false) {
        ZanaDateField(
            value = LocalDate.of(2026, 11, 30),
            onValueChange = {},
            label = "Due date",
            texts = ZanaDateTexts("Date", "Time", "OK", "Cancel", "Clear"),
            withTime = true,
            time = LocalTime.of(16, 40),
        )
    }
}
