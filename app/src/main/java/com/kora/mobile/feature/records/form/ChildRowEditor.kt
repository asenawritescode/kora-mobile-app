package com.kora.mobile.feature.records.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaSheet
import com.kora.mobile.design.components.ZanaSheetAction
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.FieldCheck
import com.kora.mobile.domain.records.FieldProblem
import com.kora.mobile.domain.records.FieldProblemKind
import com.kora.mobile.domain.records.FormRules
import com.kora.mobile.domain.records.RecordType

/**
 * Draws the control of one child field: the field, its value, a change callback and the problem text to show.
 * The form page passes its own field editor here, so a row's fields look and act like the form's.
 */
typealias ChildFieldEditor = @Composable (FieldSchema, Any?, (Any?) -> Unit, String?) -> Unit

private const val SHEET_HEIGHT_PERCENT = 0.7f

/**
 * A row's fields in a full-height sheet. Edits stay in a draft: Done checks them and hands the row back through
 * [onDone] (or shows each problem and stays open); closing the sheet drops them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChildRowEditor(
    childType: RecordType,
    initial: ChildRow,
    title: String,
    editor: ChildFieldEditor,
    onDone: (ChildRow) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    var problems by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val required = stringResource(R.string.rows_problem_required)
    val invalid = stringResource(R.string.rows_problem_invalid)
    ZanaSheet(
        title = title,
        closeLabel = stringResource(R.string.rows_close),
        onDismiss = onDismiss,
        action =
            ZanaSheetAction(stringResource(R.string.rows_done), {
                val found = FieldCheck.check(childType.fields, draft).mapValues { (_, p) -> p.words(required, invalid) }
                if (found.isEmpty()) onDone(draft) else problems = found
            }),
    ) {
        ChildRowForm(
            childType = childType,
            row = draft,
            problems = problems,
            editor = editor,
            onChange = { field, value ->
                draft = draft + (field to value)
                problems = problems - field
            },
        )
    }
}

/** The editable fields of a child row, one under another. Stateless: the sheet and the screenshots both draw it. */
@Composable
fun ChildRowForm(
    childType: RecordType,
    row: ChildRow,
    problems: Map<String, String>,
    editor: ChildFieldEditor,
    onChange: (String, Any?) -> Unit,
) {
    val minHeight = (LocalConfiguration.current.screenHeightDp * SHEET_HEIGHT_PERCENT).dp
    Column(
        modifier = Modifier.heightIn(min = minHeight).padding(bottom = ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        for (field in childType.fields) {
            if (FormRules.isLayout(field) || !FormRules.visible(field, row)) continue
            editor(field, row[field.fieldname], { onChange(field.fieldname, it) }, problems[field.fieldname])
        }
    }
}

/** The constraint's own message when it has one, else plain words for the kind. */
private fun FieldProblem.words(
    required: String,
    invalid: String,
): String =
    when {
        message.isNotBlank() -> message
        kind == FieldProblemKind.Required -> required
        else -> invalid
    }
