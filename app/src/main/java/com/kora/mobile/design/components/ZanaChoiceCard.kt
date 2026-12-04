package com.kora.mobile.design.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/**
 * One option of a radio group: the title is the option, the description says what it means. Selected is an
 * ink border of 1.5 dp on the sel fill; otherwise a 1 dp line border on paper. Put the cards in a column with
 * `Modifier.selectableGroup()` so screen readers and arrow keys treat them as one group.
 */
@Composable
fun ZanaChoiceCard(
    title: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = ZanaTheme.colors
    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = ZanaSize.touch)
                .selectable(
                    selected = selected,
                    onClick = onSelect,
                    enabled = enabled,
                    role = Role.RadioButton,
                ),
        shape = RoundedCornerShape(ZanaRadius.lg),
        colors =
            CardDefaults.cardColors(
                containerColor = if (selected) colors.sel else colors.paper,
                contentColor = colors.ink,
            ),
        border =
            BorderStroke(
                width = if (selected) ZanaBorder.selected else ZanaBorder.hairline,
                color = if (selected) colors.ink else colors.line,
            ),
    ) {
        Column(modifier = Modifier.padding(ZanaSpace.l)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = colors.ink)
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = colors.ink3)
        }
    }
}

@Preview(name = "light")
@Composable
private fun ZanaChoiceCardLightPreview() {
    ZanaTheme(dark = false) {
        ZanaChoiceCard(title = "Import a file", description = "Bring in a spreadsheet", selected = true, onSelect = {})
    }
}

@Preview(name = "dark")
@Composable
private fun ZanaChoiceCardDarkPreview() {
    ZanaTheme(dark = true) {
        ZanaChoiceCard(title = "Import a file", description = "Bring in a spreadsheet", selected = false, onSelect = {})
    }
}
