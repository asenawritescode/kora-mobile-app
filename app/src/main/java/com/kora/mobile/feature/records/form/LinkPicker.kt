package com.kora.mobile.feature.records.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.R
import com.kora.mobile.data.records.LinkOption
import com.kora.mobile.design.components.FieldSpec
import com.kora.mobile.design.components.PickerDisplay
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaAvatar
import com.kora.mobile.design.components.ZanaAvatarSize
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaFieldMarker
import com.kora.mobile.design.components.ZanaPickerField
import com.kora.mobile.design.components.ZanaPickerRow
import com.kora.mobile.design.components.ZanaSheet
import com.kora.mobile.design.components.ZanaTextField
import com.kora.mobile.design.components.opensSheet
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.di.factoryOf
import com.kora.mobile.domain.model.FieldSchema

/** What a Link or User field shows and how it is marked. [selectedLabel] is the chosen record's words. */
class LinkPickerLook(
    val selectedLabel: String?,
    val marker: ZanaFieldMarker,
    val hint: String?,
    val error: String?,
    val enabled: Boolean,
)

/**
 * A Link or User field: shows the chosen record's label; a tap opens a sheet with search. [onPick] gets the chosen
 * record, or null when the person clears an optional field. Owns its search state (one view model per field).
 */
@Composable
fun LinkPicker(
    field: FieldSchema,
    look: LinkPickerLook,
    source: LinkSource,
    onPick: (LinkOption?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: LinkPickerViewModel =
        viewModel(key = "link|${field.fieldname}", factory = factoryOf { LinkPickerViewModel(field, source) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(open) { if (open) viewModel.onOpen() }
    LinkPickerField(field, look, state, onPick, open, { open = it }, viewModel::onQuery, modifier)
}

/** The stateless field and its sheet. [open] and [onOpenChange] are the sheet's visibility. */
@Composable
internal fun LinkPickerField(
    field: FieldSchema,
    look: LinkPickerLook,
    state: LinkPickerState,
    onPick: (LinkOption?) -> Unit,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ZanaPickerField(
        spec = FieldSpec(field.label, look.marker, look.hint, look.error, maxLength = null, length = 0),
        display =
            PickerDisplay(
                valueText = look.selectedLabel.orEmpty(),
                placeholder = stringResource(R.string.records_link_placeholder),
                enabled = look.enabled,
                icon = Icons.Filled.Search,
            ),
        modifier = modifier,
        trigger = { source -> Modifier.opensSheet(source) { onOpenChange(true) } },
    )
    if (open) {
        ZanaSheet(
            title = field.label,
            closeLabel = stringResource(R.string.records_link_close),
            onDismiss = { onOpenChange(false) },
        ) {
            val canClear = look.selectedLabel != null && look.marker != ZanaFieldMarker.Required
            LinkPickerBody(field, state, canClear, onQuery) {
                onPick(it)
                onOpenChange(false)
            }
        }
    }
}

/** Search box, the state of the list, the rows, and Clear for an optional field that has a value. */
@Composable
internal fun ColumnScope.LinkPickerBody(
    field: FieldSchema,
    state: LinkPickerState,
    canClear: Boolean,
    onQuery: (String) -> Unit,
    onPick: (LinkOption?) -> Unit,
) {
    ZanaTextField(
        value = state.query,
        onValueChange = onQuery,
        label = stringResource(R.string.records_link_search_label, field.label),
        placeholder = stringResource(R.string.records_link_search_placeholder),
    )
    if (canClear) {
        ZanaButton(
            label = stringResource(R.string.records_link_clear, field.label),
            onClick = { onPick(null) },
            variant = ZanaButtonVariant.Quiet,
        )
    }
    ListStatus(state)
    Column(
        modifier = Modifier.selectableGroup().padding(bottom = ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs),
    ) {
        state.options.forEach { option ->
            ZanaPickerRow(
                label = option.label,
                hint = option.name.takeIf { it != option.label },
                selected = false,
                onClick = { onPick(option) },
                leading = { ZanaAvatar(name = option.label, size = ZanaAvatarSize.Medium) },
            )
        }
    }
}

@Composable
private fun ListStatus(state: LinkPickerState) {
    val message =
        when {
            state.status == LinkStatus.Offline -> R.string.records_link_offline to ZanaAlertTone.Warning
            state.status == LinkStatus.Failed -> R.string.records_link_failed to ZanaAlertTone.Danger
            else -> null
        }
    when {
        message != null -> {
            ZanaAlert(
                title = stringResource(message.first),
                message = "",
                modifier = Modifier.fillMaxWidth(),
                tone = message.second,
            )
        }
        state.status == LinkStatus.Loading && state.options.isEmpty() -> StatusText(R.string.records_link_loading)
        state.status == LinkStatus.Ready && state.options.isEmpty() -> StatusText(R.string.records_link_no_match)
    }
}

@Composable
private fun StatusText(text: Int) {
    Text(
        text = stringResource(text),
        style = ZanaTheme.type.body,
        color = ZanaTheme.colors.ink3,
        modifier = Modifier.padding(ZanaSpace.m),
    )
}

/**
 * The form's slot for Link and User fields: a [LinkPicker] over [source]. [onPicked] gets the field and the chosen
 * record (null when cleared). Until the record's label is known the stored name is shown.
 */
fun linkSlot(
    source: LinkSource,
    onPicked: (FieldSchema, LinkOption?) -> Unit,
): FieldSlot =
    { args ->
        val shown = args.extras.linkLabel ?: args.value?.toString()?.takeIf { it.isNotBlank() }
        val look = LinkPickerLook(shown, args.marker, args.hint, args.error, args.enabled)
        LinkPicker(args.field, look, source, { onPicked(args.field, it) })
    }
