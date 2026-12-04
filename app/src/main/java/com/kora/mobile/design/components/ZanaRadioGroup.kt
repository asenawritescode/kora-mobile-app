package com.kora.mobile.design.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/**
 * One of two to five options as stacked rows, under a [legend]. Each row is 48 dp tall with a radio, the
 * label and an optional hint; the picked row has an ink border of 1.5 dp on the sel fill. Rows are
 * radio-button nodes in a selectable group, so TalkBack reads "selected" and the position in the group.
 * Use [ZanaSelect] for more than five options. A non-null [error] is shown in red under the rows.
 */
@Composable
fun ZanaRadioGroup(
    legend: String,
    options: List<ZanaOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    marker: ZanaFieldMarker = ZanaFieldMarker.None,
    error: String? = null,
    enabled: Boolean = true,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        ZanaFieldLabel(text = legend, marker = marker)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
            options.forEach { option ->
                RadioRow(option, option.id == selectedId, enabled) { onSelect(option.id) }
            }
        }
        if (error != null) Text(error, style = ZanaTheme.type.smallStrong, color = ZanaTheme.colors.red)
    }
}

@Composable
private fun RadioRow(
    option: ZanaOption,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.md)
    val border =
        if (selected) BorderStroke(ZanaBorder.selected, colors.ink) else BorderStroke(ZanaBorder.hairline, colors.line)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = ZanaSize.touch)
                .clip(shape)
                .background(if (selected) colors.sel else colors.paper)
                .border(border, shape)
                .selectable(selected = selected, onClick = onClick, enabled = enabled, role = Role.RadioButton)
                .padding(horizontal = ZanaSpace.m, vertical = ZanaSpace.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            colors =
                RadioButtonDefaults.colors(
                    selectedColor = colors.accent,
                    unselectedColor = colors.lineControl,
                    disabledSelectedColor = colors.ink3,
                    disabledUnselectedColor = colors.line2,
                ),
        )
        Column {
            Text(
                text = option.label,
                style = if (selected) ZanaTheme.type.bodyStrong else ZanaTheme.type.body,
                color = if (enabled) colors.ink else colors.ink3,
            )
            if (option.hint != null) Text(option.hint, style = ZanaTheme.type.small, color = colors.ink3)
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ZanaRadioGroupPreview() {
    ZanaTheme(dark = isSystemInDarkTheme()) {
        ZanaRadioGroup(
            legend = "When a phone number is already in Zana",
            options = listOf(ZanaOption("skip", "Skip the row"), ZanaOption("update", "Update the customer")),
            selectedId = "skip",
            onSelect = {},
            modifier = Modifier.padding(ZanaSpace.l),
        )
    }
}
