package com.kora.mobile.design.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/**
 * Two to five views or modes of the same content. The track is surface2; the selected segment is paper.
 * Every segment is at least 48 dp tall. The caller keeps [selectedIndex] and handles [onSelect].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZanaSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    Surface(
        modifier = modifier,
        color = colors.surface2,
        shape = RoundedCornerShape(ZanaRadius.md),
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth().padding(ZanaSpace.xs),
        ) {
            options.forEachIndexed { index, label ->
                SegmentedButton(
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size, RoundedCornerShape(ZanaRadius.sm)),
                    modifier = Modifier.heightIn(min = ZanaSize.touch),
                    colors =
                        SegmentedButtonDefaults.colors(
                            activeContainerColor = colors.paper,
                            activeContentColor = colors.ink,
                            activeBorderColor = colors.surface2,
                            inactiveContainerColor = colors.surface2,
                            inactiveContentColor = colors.ink2,
                            inactiveBorderColor = colors.surface2,
                        ),
                    icon = {},
                    label = { Text(text = label, style = MaterialTheme.typography.labelLarge) },
                )
            }
        }
    }
}

@Preview(name = "light")
@Composable
private fun ZanaSegmentedLightPreview() {
    ZanaTheme(dark = false) {
        ZanaSegmented(options = listOf("Light", "Dark", "System"), selectedIndex = 2, onSelect = {})
    }
}

@Preview(name = "dark")
@Composable
private fun ZanaSegmentedDarkPreview() {
    ZanaTheme(dark = true) {
        ZanaSegmented(options = listOf("Light", "Dark", "System"), selectedIndex = 1, onSelect = {})
    }
}
