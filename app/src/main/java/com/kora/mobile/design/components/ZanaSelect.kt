package com.kora.mobile.design.components

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.theme.ZanaShapes
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** Up to this many options a select opens a menu under the field; more open a searchable list in a sheet. */
internal const val SELECT_MENU_MAX = 7

/** The words of the searchable list a long select opens. The caller supplies all of them. */
data class ZanaListTexts(
    val closeLabel: String,
    val searchLabel: String,
    val noMatch: String,
)

/**
 * Picks one value from a known list. Looks like [ZanaTextField]. With [SELECT_MENU_MAX] options or fewer
 * it opens an [ExposedDropdownMenuBox] menu of 48 dp rows; with more it opens a [ZanaSheet] holding a
 * search field and the rows. The list says which option is picked; [selectedId] null shows [placeholder].
 * The default option should be a real choice, not "Select...". [listTexts] is used only for the long list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZanaSelect(
    options: List<ZanaOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    label: String,
    listTexts: ZanaListTexts,
    modifier: Modifier = Modifier,
    marker: ZanaFieldMarker = ZanaFieldMarker.None,
    hint: String? = null,
    error: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
) {
    val spec = FieldSpec(label, marker, hint, error, maxLength = null, length = 0)
    val valueText = options.firstOrNull { it.id == selectedId }?.label.orEmpty()
    var open by rememberSaveable { mutableStateOf(false) }
    if (options.size <= SELECT_MENU_MAX) {
        ExposedDropdownMenuBox(expanded = open && enabled, onExpandedChange = { open = it }, modifier = modifier) {
            ZanaPickerField(
                spec = spec,
                display = PickerDisplay(valueText, placeholder, enabled, selectArrow(open)),
                modifier = Modifier,
                trigger = { Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable) },
            )
            ExposedDropdownMenu(
                expanded = open && enabled,
                onDismissRequest = { open = false },
                shape = ZanaShapes.medium,
                containerColor = ZanaTheme.colors.paper,
                tonalElevation = 0.dp,
            ) {
                options.forEach { option ->
                    SelectMenuRow(option, option.id == selectedId) {
                        onSelect(option.id)
                        open = false
                    }
                }
            }
        }
    } else {
        ZanaPickerField(
            spec = spec,
            display = PickerDisplay(valueText, placeholder, enabled, selectArrow(open)),
            modifier = modifier,
            trigger = { source -> Modifier.opensSheet(source) { open = true } },
        )
        if (open) {
            ZanaSheet(title = label, closeLabel = listTexts.closeLabel, onDismiss = { open = false }) {
                SelectListBody(options, selectedId, listTexts) {
                    onSelect(it)
                    open = false
                }
            }
        }
    }
}

/** One menu row of a select: 48 dp, the picked one with the sel fill and a check. */
@Composable
internal fun SelectMenuRow(
    option: ZanaOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = ZanaTheme.colors
    DropdownMenuItem(
        text = {
            Text(option.label, style = if (selected) ZanaTheme.type.bodyStrong else ZanaTheme.type.body)
        },
        onClick = onClick,
        modifier =
            Modifier
                .heightIn(min = ZanaSize.touch)
                .then(if (selected) Modifier.selectedFill() else Modifier),
        trailingIcon = if (selected) ({ PickedCheck() }) else null,
        colors = MenuDefaults.itemColors(textColor = colors.ink, trailingIconColor = colors.ink),
    )
}

/** Search field and rows of a long select, shown inside a [ZanaSheet]. */
@Composable
internal fun ColumnScope.SelectListBody(
    options: List<ZanaOption>,
    selectedId: String?,
    texts: ZanaListTexts,
    onPick: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = options.filter { it.label.contains(query.trim(), ignoreCase = true) }
    ZanaTextField(value = query, onValueChange = { query = it }, label = texts.searchLabel)
    Column(
        modifier = Modifier.selectableGroup().padding(bottom = ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs),
    ) {
        if (shown.isEmpty()) {
            Text(
                text = texts.noMatch,
                style = ZanaTheme.type.body,
                color = ZanaTheme.colors.ink3,
                modifier = Modifier.padding(ZanaSpace.m),
            )
        }
        shown.forEach { option ->
            val picked = option.id == selectedId
            ZanaPickerRow(
                label = option.label,
                hint = option.hint,
                selected = picked,
                onClick = { onPick(option.id) },
                trailing = if (picked) ({ PickedCheck() }) else null,
            )
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ZanaSelectPreview() {
    ZanaTheme(dark = isSystemInDarkTheme()) {
        Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) {
            ZanaSelect(
                options = listOf(ZanaOption("owner", "Owner"), ZanaOption("cashier", "Cashier")),
                selectedId = "cashier",
                onSelect = {},
                label = "Role",
                listTexts = ZanaListTexts("Close", "Search", "Nothing matches"),
                hint = "What this person can do",
            )
        }
    }
}
