package com.kora.mobile.design.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
class ThemeScreenshotTest {
    @Test
    fun schemesFollowTheTokens() {
        val cases =
            listOf(
                Triple(ZanaLight, ZanaLightColors, "light"),
                Triple(ZanaDark, ZanaDarkColors, "dark"),
            )
        for ((scheme, c, name) in cases) {
            assertEquals("$name background", c.surface, scheme.background)
            assertEquals("$name surface", c.paper, scheme.surface)
            assertEquals("$name primary", c.action, scheme.primary)
            assertEquals("$name onPrimary", c.paper, scheme.onPrimary)
            assertEquals("$name secondaryContainer", c.sel, scheme.secondaryContainer)
            assertEquals("$name error", c.red, scheme.error)
            assertEquals("$name outline", c.lineControl, scheme.outline)
            assertEquals("$name outlineVariant", c.line, scheme.outlineVariant)
            assertEquals("$name surfaceTint", Color.Transparent, scheme.surfaceTint)
        }
        assertNotEquals(ZanaLight.primary, ZanaDark.primary)
    }

    @Test
    fun shapesUseTheRadii() {
        val cases =
            listOf(
                ZanaShapes.small to 8f,
                ZanaShapes.medium to 12f,
                ZanaShapes.large to 16f,
                ZanaShapes.extraLarge to 28f,
            )
        for ((shape, dp) in cases) {
            val rounded = shape as RoundedCornerShape
            val px = rounded.topStart.toPx(Size(100f, 100f), Density(1f))
            assertEquals(dp, px, 0.01f)
        }
    }

    @Test
    fun parsesThemeMode() {
        val cases =
            mapOf(
                "light" to ZanaThemeMode.Light,
                "DARK" to ZanaThemeMode.Dark,
                "system" to ZanaThemeMode.System,
                "" to ZanaThemeMode.System,
            )
        for ((value, mode) in cases) assertEquals(value, mode, ZanaThemeMode.parse(value))
        assertEquals(ZanaThemeMode.System, ZanaThemeMode.parse(null))
    }

    @Test
    fun recordsMaterialSample() {
        captureLightAndDark("theme__material-sample") { MaterialSample() }
        assertFilesExist("theme__material-sample")
    }

    @Test
    fun recordsInputFocus() {
        captureLightAndDark("focus__input") {
            Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) {
                FocusField(label = "Focused", focused = true)
                FocusField(label = "Resting", focused = false)
            }
        }
        assertFilesExist("focus__input")
    }

    @Test
    fun recordsButtonFocus() {
        captureLightAndDark("focus__button") {
            Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.xl)) {
                Button(
                    onClick = {},
                    modifier = Modifier.mainAction().zanaKeyFocusRing(visible = true),
                ) { Text("Keyboard focus") }
                Button(onClick = {}, modifier = Modifier.mainAction()) { Text("Resting") }
            }
        }
        assertFilesExist("focus__button")
    }

    private fun assertFilesExist(name: String) {
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
        }
    }
}

private val fieldShape = RoundedCornerShape(ZanaRadius.md)

private fun Modifier.mainAction(): Modifier = fillMaxWidth().heightIn(min = ZanaSize.mainAction)

@Composable
private fun MaterialSample() {
    Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) {
        Button(onClick = {}, modifier = Modifier.heightIn(min = ZanaSize.mainAction)) { Text("Button") }
        OutlinedTextField(value = "Text field", onValueChange = {}, label = { Text("Label") })
        Switch(checked = true, onCheckedChange = {})
        Switch(checked = false, onCheckedChange = {})
    }
}

@Composable
private fun FocusField(
    label: String,
    focused: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs)) {
        Text(label, style = ZanaTheme.type.caption, color = ZanaTheme.colors.ink3)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = ZanaSize.touch)
                .zanaInputFocus(focused = focused, radius = ZanaRadius.md)
                .then(if (focused) Modifier else Modifier.border(1.dp, ZanaTheme.colors.lineControl, fieldShape))
                .padding(ZanaSpace.m),
        ) {
            Text("KES 1,240.00", style = ZanaTheme.type.input, color = ZanaTheme.colors.ink)
        }
    }
}
