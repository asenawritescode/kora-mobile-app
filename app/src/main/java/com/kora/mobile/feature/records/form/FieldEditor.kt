package com.kora.mobile.feature.records.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaDateField
import com.kora.mobile.design.components.ZanaDateTexts
import com.kora.mobile.design.components.ZanaFieldLabel
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.components.ZanaListTexts
import com.kora.mobile.design.components.ZanaMoneyField
import com.kora.mobile.design.components.ZanaOption
import com.kora.mobile.design.components.ZanaSelect
import com.kora.mobile.design.components.ZanaSwitch
import com.kora.mobile.design.components.ZanaTextArea
import com.kora.mobile.design.components.ZanaTextField
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.FieldDisplay
import com.kora.mobile.domain.records.FieldProblem
import com.kora.mobile.domain.records.FieldProblemKind
import com.kora.mobile.domain.records.Shown
import java.time.LocalTime
import java.util.Locale

private val sectionTypes = setOf("Section Break", "Heading")
private val skippedLayout = setOf("Column Break", "Tab Break", "HTML", "Button")
private val numberKinds = setOf("Int", "Float", "Percent")

/** Whether a field is asked for in words next to its label: "(required)" or "(optional)", never both. */
fun markerFor(required: Boolean): ZanaFieldMarker = if (required) ZanaFieldMarker.Required else ZanaFieldMarker.Optional

/**
 * The control for one field, chosen by its `fieldtype` only. Layout types become a section title or nothing; a
 * read-only field is a plain value row; Link, User, Table and Attach Image go to [slots]; a type this app does not
 * know shows its value as text, or, when it is required and empty, the "finish on a computer" row.
 *
 * [value] is the form's value (see [FieldValues]); [onChange] gets the same kind. [problem] is the sentence under
 * the field. [required] is already decided (`FormRules.required`); [readOnly] is "not editable" by `FormRules`.
 */
@Composable
fun FieldEditor(
    field: FieldSchema,
    value: Any?,
    onChange: (Any?) -> Unit,
    problem: String?,
    enabled: Boolean,
    slots: FieldSlots,
    modifier: Modifier = Modifier,
    required: Boolean = field.reqd,
    readOnly: Boolean = field.readOnly,
    currency: Currency = Currency.PLAIN,
    extras: SlotExtras = SlotExtras(),
) {
    val marker = markerFor(required)
    val hint = field.description?.takeIf { it.isNotBlank() }
    when {
        field.fieldtype in sectionTypes -> SectionTitle(field.label, modifier)
        field.fieldtype in skippedLayout -> Unit
        readOnly -> ReadOnlyRow(field, value, currency, modifier)
        else -> {
            val frame = FieldFrame(problem, enabled, marker, hint, required)
            EditableField(field, value, onChange, frame, Slots(slots, extras), currency, modifier)
        }
    }
}

/** The look-and-feel inputs every editable control shares. */
private class FieldFrame(
    val problem: String?,
    val enabled: Boolean,
    val marker: ZanaFieldMarker,
    val hint: String?,
    val required: Boolean,
)

/** The slot set with what the slots need besides the field itself. */
private class Slots(
    val set: FieldSlots,
    val extras: SlotExtras,
)

@Composable
private fun EditableField(
    field: FieldSchema,
    value: Any?,
    onChange: (Any?) -> Unit,
    frame: FieldFrame,
    slots: Slots,
    currency: Currency,
    modifier: Modifier,
) {
    val type = field.fieldtype
    when {
        FieldValues.isChoice(field) -> ChoiceField(field, value, onChange, frame, modifier)
        type == "Data" -> TextEntry(field, value, onChange, frame, modifier)
        type == "Text" -> {
            ZanaTextArea(
                value = FieldValues.text(field, value),
                onValueChange = onChange,
                label = field.label,
                modifier = modifier,
                marker = frame.marker,
                hint = frame.hint,
                error = frame.problem,
                enabled = frame.enabled,
            )
        }
        type in numberKinds -> NumberField(field, value, onChange, frame, modifier)
        type == "Currency" -> {
            ZanaMoneyField(
                value = FieldValues.text(field, value),
                onValueChange = onChange,
                label = field.label,
                currency = currency,
                modifier = modifier,
                marker = frame.marker,
                hint = frame.hint,
                error = frame.problem,
                enabled = frame.enabled,
            )
        }
        type == "Check" -> {
            ZanaSwitch(FieldValues.checked(value), field.label, { onChange(it) }, modifier, frame.enabled)
        }
        type == "Date" || type == "Datetime" -> DateEditor(field, value, onChange, frame, modifier)
        type == "Link" || type == "User" -> slotOf(slots.set.link, field, value, onChange, frame, slots.extras)
        type == "Table" -> slotOf(slots.set.table, field, value, onChange, frame, slots.extras)
        type == "Attach Image" -> slotOf(slots.set.image, field, value, onChange, frame, slots.extras)
        else -> UnknownField(field, value, currency, modifier)
    }
}

@Composable
private fun slotOf(
    slot: FieldSlot,
    field: FieldSchema,
    value: Any?,
    onChange: (Any?) -> Unit,
    frame: FieldFrame,
    extras: SlotExtras,
) {
    slot(FieldSlotArgs(field, value, onChange, frame.problem, frame.marker, frame.hint, frame.enabled, extras))
}

@Composable
private fun TextEntry(
    field: FieldSchema,
    value: Any?,
    onChange: (Any?) -> Unit,
    frame: FieldFrame,
    modifier: Modifier,
) {
    ZanaTextField(
        value = FieldValues.text(field, value),
        onValueChange = onChange,
        label = field.label,
        modifier = modifier,
        marker = frame.marker,
        hint = frame.hint,
        error = frame.problem,
        enabled = frame.enabled,
    )
}

@Composable
private fun NumberField(
    field: FieldSchema,
    value: Any?,
    onChange: (Any?) -> Unit,
    frame: FieldFrame,
    modifier: Modifier,
) {
    val keyboard = if (field.fieldtype == "Int") KeyboardType.Number else KeyboardType.Decimal
    ZanaTextField(
        value = FieldValues.text(field, value),
        onValueChange = { onChange(FieldValues.typedNumber(field, it)) },
        label = field.label,
        modifier = modifier,
        marker = frame.marker,
        hint = frame.hint,
        error = frame.problem,
        suffix = if (field.fieldtype == "Percent") "%" else null,
        enabled = frame.enabled,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
    )
}

@Composable
private fun ChoiceField(
    field: FieldSchema,
    value: Any?,
    onChange: (Any?) -> Unit,
    frame: FieldFrame,
    modifier: Modifier,
) {
    val none = stringResource(R.string.records_field_choice_none)
    val options =
        remember(field.options, frame.required, none) {
            val listed = FieldValues.choices(field).map { ZanaOption(it, it) }
            if (frame.required) listed else listOf(ZanaOption("", none)) + listed
        }
    val texts =
        ZanaListTexts(
            closeLabel = stringResource(R.string.records_field_list_close),
            searchLabel = stringResource(R.string.records_field_list_search),
            noMatch = stringResource(R.string.records_field_list_no_match),
        )
    ZanaSelect(
        options = options,
        selectedId = FieldValues.text(field, value).ifEmpty { null },
        onSelect = { onChange(it.ifEmpty { null }) },
        label = field.label,
        listTexts = texts,
        modifier = modifier,
        marker = frame.marker,
        hint = frame.hint,
        error = frame.problem,
        placeholder = stringResource(R.string.records_field_choose_one),
        enabled = frame.enabled,
    )
}

@Composable
private fun DateEditor(
    field: FieldSchema,
    value: Any?,
    onChange: (Any?) -> Unit,
    frame: FieldFrame,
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
            value = FieldValues.date(value),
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
    val local = FieldValues.dateTime(value)
    ZanaDateField(
        value = local?.toLocalDate(),
        onValueChange = { date ->
            onChange(date?.let { FieldValues.storedDateTime(FieldValues.atTime(it, local?.toLocalTime())) })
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
    if (date != null && time != null) onChange(FieldValues.storedDateTime(FieldValues.atTime(date, time)))
}

@Composable
private fun SectionTitle(
    title: String,
    modifier: Modifier,
) {
    if (title.isBlank()) return
    Text(
        text = title,
        style = ZanaTheme.type.bodyStrong,
        color = ZanaTheme.colors.ink,
        modifier = modifier.fillMaxWidth().padding(top = ZanaSpace.m),
    )
}

@Composable
private fun ReadOnlyRow(
    field: FieldSchema,
    value: Any?,
    currency: Currency,
    modifier: Modifier,
) {
    val text = shownText(FieldDisplay.display(field, value, currency, Locale.getDefault()))
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
        ZanaFieldLabel(field.label)
        Text(text, style = ZanaTheme.type.body, color = ZanaTheme.colors.ink)
    }
}

@Composable
private fun shownText(shown: Shown): String =
    when (shown) {
        is Shown.Text -> shown.text
        is Shown.YesNo ->
            stringResource(if (shown.yes) R.string.records_field_yes else R.string.records_field_no)
        is Shown.Image -> shown.path.substringAfterLast('/')
        Shown.Empty -> stringResource(R.string.records_field_no_value)
    }

/** A type this app does not know: its value as text when it has one, else (when required) the finish row. */
@Composable
private fun UnknownField(
    field: FieldSchema,
    value: Any?,
    currency: Currency,
    modifier: Modifier,
) {
    when {
        !FieldValues.isBlank(value) -> ReadOnlyRow(field, value, currency, modifier)
        field.reqd -> FinishOnComputerRow(field.label, modifier)
    }
}

/** The row for a field the phone cannot fill in: a calm notice naming it, never an empty gap. */
@Composable
fun FinishOnComputerRow(
    label: String,
    modifier: Modifier = Modifier,
) {
    ZanaAlert(
        title = stringResource(R.string.records_field_finish_title),
        message = stringResource(R.string.records_field_finish_message, label),
        modifier = modifier,
        tone = ZanaAlertTone.Info,
    )
}

/** The sentence under a field for a [problem] from the checks; a constraint's own message wins. */
@Composable
fun fieldProblemText(problem: FieldProblem): String {
    if (problem.message.isNotBlank()) return problem.message
    val id =
        when (problem.kind) {
            FieldProblemKind.Required -> R.string.records_field_problem_required
            FieldProblemKind.TooSmall -> R.string.records_field_problem_too_small
            FieldProblemKind.TooLarge -> R.string.records_field_problem_too_large
            FieldProblemKind.TooShort -> R.string.records_field_problem_too_short
            FieldProblemKind.TooLong -> R.string.records_field_problem_too_long
            FieldProblemKind.WrongFormat -> R.string.records_field_problem_wrong_format
            FieldProblemKind.NotAllowed -> R.string.records_field_problem_not_allowed
            FieldProblemKind.Refused -> R.string.records_field_problem_refused
        }
    return stringResource(id)
}
