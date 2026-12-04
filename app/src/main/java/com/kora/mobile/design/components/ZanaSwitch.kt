package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaTheme

/**
 * Setting that takes effect at once. The label names the setting; the whole row is one 48 dp target.
 * The switch is on the accent track when on and on the strong line when off.
 */
@Composable
fun ZanaSwitch(
    checked: Boolean,
    label: String,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = ZanaTheme.colors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = ZanaSize.touch)
                .toggleable(
                    value = checked,
                    onValueChange = onCheckedChange,
                    enabled = enabled,
                    role = Role.Switch,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.ink,
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors =
                SwitchDefaults.colors(
                    checkedTrackColor = colors.accent,
                    checkedBorderColor = colors.accent,
                    checkedThumbColor = colors.paper,
                    uncheckedTrackColor = colors.lineStrong,
                    uncheckedBorderColor = colors.lineStrong,
                    uncheckedThumbColor = colors.paper,
                ),
        )
    }
}

@Preview(name = "light")
@Composable
private fun ZanaSwitchLightPreview() {
    ZanaTheme(dark = false) {
        ZanaSwitch(checked = true, label = "Notify me about sales", onCheckedChange = {})
    }
}

@Preview(name = "dark")
@Composable
private fun ZanaSwitchDarkPreview() {
    ZanaTheme(dark = true) {
        ZanaSwitch(checked = false, label = "Notify me about sales", onCheckedChange = {})
    }
}
