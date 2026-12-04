package com.kora.mobile.feature.records.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaFieldLabel
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.FieldDisplay
import com.kora.mobile.domain.records.FieldProblem
import com.kora.mobile.domain.records.FieldProblemKind
import com.kora.mobile.domain.records.Shown
import java.util.Locale

@Composable
internal fun SectionTitle(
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
internal fun ReadOnlyRow(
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
internal fun UnknownField(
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
