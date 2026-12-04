package com.kora.mobile.feature.records.form

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaFieldLabel
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.design.components.ZanaToastResult
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.domain.records.Shown
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import java.util.Locale

/** The row open in the sheet: its values, whether it is not in the table yet, and its place for "Row N". */
private data class Editing(
    val row: ChildRow,
    val isNew: Boolean,
    val number: Int,
)

/**
 * Edit a Table field on a phone: one card per row (title and up to three values), "Add row", tap a card to edit it
 * in a sheet, and a remove button with an Undo toast on [toasts]. [tableField] is the Table field of the parent,
 * [childType] its child record type. Rows go in and come out through [rows] and [onRowsChange]; nothing is kept
 * here except which row is open. [problem] is the table's own error line. [editor] draws each child field.
 */
@Composable
fun ChildRows(
    tableField: FieldSchema,
    childType: RecordType,
    rows: List<ChildRow>,
    onRowsChange: (List<ChildRow>) -> Unit,
    editor: ChildFieldEditor,
    toasts: ZanaSnackbarState,
    modifier: Modifier = Modifier,
    problem: String? = null,
    enabled: Boolean = true,
    currency: Currency = Currency.PLAIN,
    locale: Locale = Locale.getDefault(),
    now: () -> ZonedDateTime = ZonedDateTime::now,
) {
    var editing by remember { mutableStateOf<Editing?>(null) }
    val latestRows by rememberUpdatedState(rows)
    val latestChange by rememberUpdatedState(onRowsChange)
    val scope = rememberCoroutineScope()
    val removedText = stringResource(R.string.rows_removed)
    val undoText = stringResource(R.string.rows_undo)
    val marker = if (tableField.reqd) ZanaFieldMarker.Required else ZanaFieldMarker.Optional
    val removeRow: (ChildRow) -> Unit = { row ->
        val (left, removed) = ChildRowOps.remove(latestRows, ChildRowOps.nameOf(row))
        if (removed != null) {
            latestChange(left)
            scope.launch {
                val result = toasts.show(removedText, undoText)
                if (result == ZanaToastResult.ActionPerformed) latestChange(ChildRowOps.restore(latestRows, removed))
            }
        }
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        ZanaFieldLabel(text = tableField.label, marker = marker)
        if (rows.isEmpty()) {
            Text(stringResource(R.string.rows_empty), style = ZanaTheme.type.small, color = ZanaTheme.colors.ink3)
        }
        rows.forEachIndexed { index, row ->
            val summary = ChildRowSummary.of(row, childType, currency, locale)
            RowCard(
                summary = summary,
                number = index + 1,
                enabled = enabled,
                onOpen = { editing = Editing(row, isNew = false, number = index + 1) },
                onRemove = { removeRow(row) },
            )
        }
        if (problem != null) {
            Text(
                text = problem,
                style = ZanaTheme.type.small,
                color = ZanaTheme.colors.redInk,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        ZanaButton(
            label = stringResource(R.string.rows_add),
            onClick = {
                editing = Editing(ChildRowOps.newRow(childType.fields, now()), isNew = true, number = rows.size + 1)
            },
            variant = ZanaButtonVariant.Secondary,
            icon = Icons.Filled.Add,
            enabled = enabled,
        )
    }
    editing?.let { open ->
        val title = rowTitle(ChildRowSummary.of(open.row, childType, currency, locale), open)
        ChildRowEditor(
            childType = childType,
            initial = open.row,
            title = title,
            editor = editor,
            onDone = { done ->
                latestChange(if (open.isNew) ChildRowOps.add(latestRows, done) else ChildRowOps.edit(latestRows, done))
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun rowTitle(
    summary: RowSummary,
    open: Editing,
): String =
    if (open.isNew) {
        stringResource(R.string.rows_new)
    } else {
        titleText(summary.title) ?: stringResource(R.string.rows_untitled, open.number)
    }

@Composable
private fun titleText(shown: Shown): String? = if (shown == Shown.Empty) null else shownText(shown)

@Composable
private fun shownText(shown: Shown): String =
    when (shown) {
        is Shown.Text -> shown.text
        is Shown.YesNo -> stringResource(if (shown.yes) R.string.rows_yes else R.string.rows_no)
        is Shown.Image -> stringResource(R.string.rows_photo)
        Shown.Empty -> ""
    }

/** One row as a card: tapping the text opens the row, the 48 dp button at the end removes it. */
@Composable
private fun RowCard(
    summary: RowSummary,
    number: Int,
    enabled: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = ZanaTheme.colors
    val title = titleText(summary.title) ?: stringResource(R.string.rows_untitled, number)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ZanaRadius.lg),
        color = colors.paper,
        border = BorderStroke(ZanaBorder.hairline, colors.line),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = ZanaSize.touch)
                        .clickable(enabled = enabled, role = Role.Button, onClick = onOpen)
                        .padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.m),
                verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs),
            ) {
                Text(title, style = ZanaTheme.type.bodyStrong, color = colors.ink)
                for (cell in summary.cells) {
                    Text(
                        text = stringResource(R.string.rows_cell, cell.label, shownText(cell.shown)),
                        style = ZanaTheme.type.small,
                        color = colors.ink2,
                    )
                }
            }
            ZanaIconButton(
                icon = Icons.Filled.Close,
                contentDescription = stringResource(R.string.rows_remove, title),
                onClick = onRemove,
                enabled = enabled,
            )
        }
    }
}
