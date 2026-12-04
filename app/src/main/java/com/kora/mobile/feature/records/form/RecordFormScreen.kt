package com.kora.mobile.feature.records.form

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaDialog
import com.kora.mobile.design.components.ZanaEmptyKind
import com.kora.mobile.design.components.ZanaEmptyState
import com.kora.mobile.design.components.ZanaSkeleton
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.FormRules
import com.kora.mobile.feature.states.LoadErrorPage
import com.kora.mobile.frame.ZanaTopBar

/**
 * The create and edit page: a top bar, one column of editors, and Save pinned at the bottom. [slots] holds the
 * controls other tickets provide (link, table, image); the page asks before it drops typed changes.
 * [animated] false stops the loading shimmer (screenshots).
 */
@Composable
fun RecordFormScreen(
    state: RecordFormUiState,
    actions: RecordFormActions,
    slots: FieldSlots,
    modifier: Modifier = Modifier,
    currency: Currency = Currency.PLAIN,
    animated: Boolean = true,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val close: () -> Unit = {
        if (state.dirty) {
            asking = true
        } else {
            actions.onClose()
        }
    }
    BackHandler(onBack = close)
    Column(modifier.fillMaxSize().background(ZanaTheme.colors.paper).imePadding()) {
        ZanaTopBar(title = titleOf(state), onBack = close)
        when (state.load) {
            FormLoad.Ready -> FormBody(state, actions, slots, currency, Modifier.weight(1f))
            FormLoad.Loading -> LoadingBody(animated)
            else -> LoadProblem(state.load, actions)
        }
    }
    if (asking) {
        ZanaDialog(
            title = stringResource(R.string.records_form_discard_title),
            text = stringResource(R.string.records_form_discard_text),
            confirmLabel = stringResource(R.string.records_form_discard_confirm),
            dismissLabel = stringResource(R.string.records_form_discard_keep),
            onConfirm = {
                asking = false
                actions.onClose()
            },
            onDismiss = { asking = false },
            destructive = true,
        )
    }
}

@Composable
private fun titleOf(state: RecordFormUiState): String {
    val type = state.type ?: return ""
    if (state.isNew) return stringResource(R.string.records_form_new_title, type.label)
    val title = state.values[type.titleField]?.toString().orEmpty()
    return title.ifBlank { state.recordName.orEmpty() }
}

@Composable
private fun LoadingBody(animated: Boolean) {
    val label = stringResource(R.string.records_form_loading)
    Column(
        modifier = Modifier.fillMaxSize().padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.l),
    ) {
        repeat(LOADING_ROWS) {
            ZanaSkeleton(label, Modifier.fillMaxWidth().height(ZanaSize.touch), animated)
        }
    }
}

@Composable
private fun LoadProblem(
    load: FormLoad,
    actions: RecordFormActions,
) {
    when (load) {
        FormLoad.NotFound ->
            ZanaEmptyState(
                kind = ZanaEmptyKind.NoResults,
                title = stringResource(R.string.records_form_gone_title),
                text = stringResource(R.string.records_form_gone_text),
                actionLabel = stringResource(R.string.records_form_gone_action),
                onAction = actions.onClose,
            )
        FormLoad.Refused ->
            ZanaEmptyState(
                kind = ZanaEmptyKind.NoAccess,
                title = stringResource(R.string.records_form_no_access_title),
                text = stringResource(R.string.records_form_no_access_text),
                actionLabel = stringResource(R.string.records_form_gone_action),
                onAction = actions.onClose,
            )
        else -> LoadErrorPage(code = stringResource(R.string.records_form_load_code), onRetry = actions.onRetry)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FormBody(
    state: RecordFormUiState,
    actions: RecordFormActions,
    slots: FieldSlots,
    currency: Currency,
    modifier: Modifier,
) {
    val requesters = remember { mutableMapOf<String, BringIntoViewRequester>() }
    LaunchedEffect(state.issues, state.tableIssues) {
        state.firstProblem?.let { requesters[it]?.bringIntoView() }
    }
    Column(modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.l),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.l),
        ) {
            Notices(state, actions)
            for (field in state.shownFields) {
                val requester = requesters.getOrPut(field.fieldname) { BringIntoViewRequester() }
                FormField(field, state, actions, slots, currency, Modifier.bringIntoViewRequester(requester))
            }
        }
        if (state.supported && state.allowed) SaveBar(state, actions.onSave)
    }
}

@Composable
private fun FormField(
    field: FieldSchema,
    state: RecordFormUiState,
    actions: RecordFormActions,
    slots: FieldSlots,
    currency: Currency,
    modifier: Modifier,
) {
    val name = field.fieldname
    val editable = FormRules.editable(field, state.isNew)
    val label = state.linkLabels[name]
    val shown = if (!editable && label != null) label else state.values[name]
    val child = field.options?.let { state.childTypes[it] }
    val extras = SlotExtras(label, child, rowEditorFor(state, currency))
    FieldEditor(
        field = field,
        value = shown,
        onChange = { actions.onChange(name, it) },
        problem = problemText(state, name),
        enabled = !state.saving,
        slots = slots,
        modifier = modifier,
        required = FormRules.required(field, state.values),
        readOnly = !editable,
        currency = currency,
        extras = extras,
    )
}

@Composable
private fun problemText(
    state: RecordFormUiState,
    name: String,
): String? =
    when (val issue = state.issues[name]) {
        is FieldIssue.Checked -> fieldProblemText(issue.problem)
        is FieldIssue.Said -> issue.text
        null -> state.tableIssues[name]
    }

/** Draws one field of a child row with the form's own editors; a row never holds another table or photo. */
private fun rowEditorFor(
    state: RecordFormUiState,
    currency: Currency,
): RowEditor =
    { field, value, onChange, problem ->
        FieldEditor(
            field = field,
            value = value,
            onChange = onChange,
            problem = problem,
            enabled = !state.saving,
            slots = FieldSlots(),
            required = field.reqd,
            readOnly = !FormRules.editable(field, isNew = true),
            currency = currency,
        )
    }

private const val LOADING_ROWS = 5
