package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.theme.ZanaSpace
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaSelectionControlsScreenshotTest {
    @Test
    fun recordsEveryControlStateLightAndDark() {
        captureLightAndDark("checkbox__off-on-mixed") { Stack { checkboxes() } }
        captureLightAndDark("switch__on-off") { Stack { switches() } }
        captureLightAndDark("segmented__three-options") { Stack { segmented() } }
        captureLightAndDark("choice-cards__selected-and-not") { Stack { choiceCards() } }
        val names =
            listOf(
                "checkbox__off-on-mixed",
                "switch__on-off",
                "segmented__three-options",
                "choice-cards__selected-and-not",
            )
        for (name in names) {
            for (theme in listOf("light", "dark")) {
                assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
            }
        }
    }

    @Composable
    private fun Stack(content: @Composable () -> Unit) {
        Column(modifier = Modifier.padding(ZanaSpace.l)) { content() }
    }

    @Composable
    private fun checkboxes() {
        ZanaCheckbox(ToggleableState.Off, "Grace Wanjiku", onClick = {})
        ZanaCheckbox(ToggleableState.On, "Peter Mwangi", onClick = {})
        ZanaCheckbox(ToggleableState.Indeterminate, "Select all 12 on this page", onClick = {})
    }

    @Composable
    private fun switches() {
        ZanaSwitch(checked = true, label = "Notify me about sales", onCheckedChange = {})
        ZanaSwitch(checked = false, label = "Quiet hours", onCheckedChange = {})
    }

    @Composable
    private fun segmented() {
        ZanaSegmented(listOf("Light", "Dark", "System"), selectedIndex = 2, onSelect = {})
    }

    @Composable
    private fun choiceCards() {
        Column(modifier = Modifier.selectableGroup()) {
            ZanaChoiceCard("Import a file", "Bring in a spreadsheet", selected = true, onSelect = {})
            ZanaChoiceCard("Start empty", "Add customers one by one", selected = false, onSelect = {})
        }
    }
}
