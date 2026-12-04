package com.kora.mobile.design.components

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular

/** One result of a [ZanaCombobox]: the [name], a [detail] line (phone, group) and a key [number] on the right. */
data class ZanaComboboxItem(
    val id: String,
    val name: String,
    val detail: String? = null,
    val number: String? = null,
)

/** The "Add ... as a new ..." row. [label] already names what is added, for example `Add "Jo" as a new customer`. */
data class ZanaComboboxAddNew(
    val label: String,
    val onClick: () -> Unit,
)

/** The words of a combobox's search sheet. [searchLabel] and [searchPlaceholder] say what can be searched by. */
data class ZanaComboboxTexts(
    val sheetTitle: String,
    val closeLabel: String,
    val searchLabel: String,
    val searchPlaceholder: String,
    val noMatch: String,
)

/**
 * Searches and picks one record out of many (a customer, a supplier). The field looks like [ZanaTextField]
 * and shows the [selected] record's name; tapping it opens a [ZanaSheet] with a search field, result rows
 * (avatar, name, detail, number) and, when nothing matches and [addNew] is given, the add-new row.
 *
 * The search runs outside: the caller owns [query], filters or fetches, and passes the matching [items].
 * The picked row (`selectedId`) has the sel fill. TalkBack: a dropdown-list node named by the label with the
 * chosen record as its state; result rows are radio-button nodes with "selected".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZanaCombobox(
    items: List<ZanaComboboxItem>,
    selected: ZanaComboboxItem?,
    onSelect: (ZanaComboboxItem) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
    texts: ZanaComboboxTexts,
    modifier: Modifier = Modifier,
    marker: ZanaFieldMarker = ZanaFieldMarker.None,
    hint: String? = null,
    error: String? = null,
    placeholder: String? = null,
    addNew: ZanaComboboxAddNew? = null,
    enabled: Boolean = true,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    ZanaPickerField(
        spec = FieldSpec(label, marker, hint, error, maxLength = null, length = 0),
        display = PickerDisplay(selected?.name.orEmpty(), placeholder, enabled, Icons.Filled.Search),
        modifier = modifier,
        trigger = { source -> Modifier.opensSheet(source) { open = true } },
    )
    if (open) {
        ZanaSheet(title = texts.sheetTitle, closeLabel = texts.closeLabel, onDismiss = { open = false }) {
            ComboboxBody(items, selected?.id, query, onQueryChange, texts, addNew) {
                onSelect(it)
                open = false
            }
        }
    }
}

/** Search field, results and add-new row, shown inside the combobox's sheet. */
@Composable
internal fun ColumnScope.ComboboxBody(
    items: List<ZanaComboboxItem>,
    selectedId: String?,
    query: String,
    onQueryChange: (String) -> Unit,
    texts: ZanaComboboxTexts,
    addNew: ZanaComboboxAddNew?,
    onPick: (ZanaComboboxItem) -> Unit,
) {
    ZanaTextField(
        value = query,
        onValueChange = onQueryChange,
        label = texts.searchLabel,
        placeholder = texts.searchPlaceholder,
    )
    Column(
        modifier = Modifier.selectableGroup().padding(bottom = ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs),
    ) {
        items.forEach { item ->
            ZanaPickerRow(
                label = item.name,
                hint = item.detail,
                selected = item.id == selectedId,
                onClick = { onPick(item) },
                leading = { ZanaAvatar(name = item.name, size = ZanaAvatarSize.Medium) },
                trailing = item.number?.let { number -> { NumberText(number) } },
            )
        }
        if (items.isEmpty()) {
            if (addNew != null) AddNewRow(addNew) else NoMatch(texts.noMatch)
        }
    }
}

@Composable
private fun NumberText(number: String) {
    Text(
        text = number,
        style = ZanaTheme.type.small.tabular(),
        color = ZanaTheme.colors.ink3,
        maxLines = 1,
        overflow = TextOverflow.Clip,
    )
}

@Composable
private fun NoMatch(text: String) {
    Text(text, style = ZanaTheme.type.body, color = ZanaTheme.colors.ink3, modifier = Modifier.padding(ZanaSpace.m))
}

@Composable
private fun AddNewRow(addNew: ZanaComboboxAddNew) {
    val colors = ZanaTheme.colors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = ZanaSize.touch)
                .clip(RoundedCornerShape(ZanaRadius.md))
                .clickable(role = Role.Button, onClick = addNew.onClick)
                .padding(horizontal = ZanaSpace.m, vertical = ZanaSpace.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = colors.accent)
        Text(addNew.label, style = ZanaTheme.type.bodyStrong, color = colors.ink)
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ZanaComboboxPreview() {
    ZanaTheme(dark = isSystemInDarkTheme()) {
        ZanaCombobox(
            items = emptyList(),
            selected = ZanaComboboxItem("1", "Grace Wanjiku"),
            onSelect = {},
            query = "",
            onQueryChange = {},
            label = "Customer",
            texts = ZanaComboboxTexts("Customer", "Close", "Search", "Name or phone", "No customer matches"),
            modifier = Modifier.padding(ZanaSpace.l),
        )
    }
}
