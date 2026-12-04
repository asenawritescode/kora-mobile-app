package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/**
 * Checkbox row: off, on or mixed (select-all with some rows chosen). The whole row, label included, is one
 * 48 dp target. [onClick] is called on a tap; the caller decides the next state.
 */
@Composable
fun ZanaCheckbox(
    state: ToggleableState,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = ZanaTheme.colors
    Row(
        modifier =
            modifier
                .defaultMinSize(minHeight = ZanaSize.touch)
                .triStateToggleable(
                    state = state,
                    onClick = onClick,
                    enabled = enabled,
                    role = Role.Checkbox,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TriStateCheckbox(
            state = state,
            onClick = null,
            enabled = enabled,
            colors =
                CheckboxDefaults.colors(
                    checkedColor = colors.accent,
                    uncheckedColor = colors.lineControl,
                    checkmarkColor = colors.onAccent,
                ),
        )
        Spacer(Modifier.width(ZanaSpace.s))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = colors.ink)
    }
}

@Preview(name = "light")
@Composable
private fun ZanaCheckboxLightPreview() {
    ZanaTheme(dark = false) {
        ZanaCheckbox(state = ToggleableState.Indeterminate, label = "Select all", onClick = {})
    }
}

@Preview(name = "dark")
@Composable
private fun ZanaCheckboxDarkPreview() {
    ZanaTheme(dark = true) {
        ZanaCheckbox(state = ToggleableState.On, label = "Select all", onClick = {})
    }
}
