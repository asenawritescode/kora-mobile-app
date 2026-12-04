package com.kora.mobile.feature.records.form

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.components.ZanaListTexts
import com.kora.mobile.design.components.ZanaMoneyField
import com.kora.mobile.design.components.ZanaOption
import com.kora.mobile.design.components.ZanaSelect
import com.kora.mobile.design.components.ZanaSwitch
import com.kora.mobile.design.components.ZanaTextArea
import com.kora.mobile.design.components.ZanaTextField
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.FieldSchema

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
            val frame = FieldLook(problem, enabled, marker, hint, required)
            EditableField(field, value, onChange, frame, Slots(slots, extras), currency, modifier)
        }
    }
}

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
    frame: FieldLook,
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
    frame: FieldLook,
    extras: SlotExtras,
) {
    slot(FieldSlotArgs(field, value, onChange, frame, extras))
}

@Composable
private fun TextEntry(
    field: FieldSchema,
    value: Any?,
    onChange: (Any?) -> Unit,
    frame: FieldLook,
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
    frame: FieldLook,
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
    frame: FieldLook,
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
