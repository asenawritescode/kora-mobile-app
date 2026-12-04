package com.kora.mobile.feature.records.form

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaDateField
import com.kora.mobile.design.components.ZanaDateTexts
import com.kora.mobile.domain.model.FieldSchema
import java.time.LocalTime

@Composable
internal fun DateEditor(
    field: FieldSchema,
    value: Any?,
    onChange: (Any?) -> Unit,
    frame: FieldLook,
    modifier: Modifier,
) {
    val texts =
        ZanaDateTexts(
            datePickTitle = stringResource(R.string.records_field_date_pick_title),
            timePickTitle = stringResource(R.string.records_field_time_pick_title),
            confirm = stringResource(R.string.records_field_date_confirm),
            cancel = stringResource(R.string.records_field_date_cancel),
            clear = stringResource(R.string.records_field_date_clear),
        )
    if (field.fieldtype == "Date") {
        ZanaDateField(
            value = DateValues.date(value),
            onValueChange = { onChange(it?.toString()) },
            label = field.label,
            texts = texts,
            modifier = modifier,
            required = frame.required,
            hint = frame.hint,
            error = frame.problem,
            enabled = frame.enabled,
        )
        return
    }
    val local = DateValues.dateTime(value)
    ZanaDateField(
        value = local?.toLocalDate(),
        onValueChange = { date ->
            onChange(date?.let { DateValues.stored(DateValues.atTime(it, local?.toLocalTime())) })
        },
        label = field.label,
        texts = texts,
        modifier = modifier,
        required = frame.required,
        hint = frame.hint,
        error = frame.problem,
        enabled = frame.enabled,
        withTime = true,
        time = local?.toLocalTime(),
        onTimeChange = { time -> pickTime(local?.toLocalDate(), time, onChange) },
    )
}

/** A chosen time only means something on a chosen day; clearing the field clears both through the date. */
private fun pickTime(
    date: java.time.LocalDate?,
    time: LocalTime?,
    onChange: (Any?) -> Unit,
) {
    if (date != null && time != null) onChange(DateValues.stored(DateValues.atTime(date, time)))
}
