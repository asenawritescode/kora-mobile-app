package com.kora.mobile.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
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
class TypeScreenshotTest {
    @Test
    fun recordsTypeScaleLightAndDark() {
        captureLightAndDark("type__scale") {
            Themed { TypeScale(scaleStyles(DefaultZanaType)) }
        }
        assertFilesExist("type__scale")
    }

    @Test
    fun recordsTypeScaleAtLargestFontScale() {
        captureLightAndDark("type__scale-largest") {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                Themed { TypeScale(scaleStyles(DefaultZanaType).filter { it.first in LARGEST_SAMPLE_NAMES }) }
            }
        }
        assertFilesExist("type__scale-largest")
    }

    private fun assertFilesExist(name: String) {
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
        }
    }

    private companion object {
        // Styles that carry labels and amounts; a 2.0 font scale must not truncate them.
        val LARGEST_SAMPLE_NAMES = setOf("pageTitle", "body", "bodyStrong", "button", "tabLabel")
    }
}

/** Provides the Zana colours for the current system theme, and the type scale. */
@Composable
private fun Themed(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) ZanaDarkColors else ZanaLightColors
    CompositionLocalProvider(
        LocalZanaColors provides colors,
        LocalZanaType provides DefaultZanaType,
        content = content,
    )
}

private fun scaleStyles(type: ZanaType): List<Pair<String, TextStyle>> =
    listOf(
        "pageTitle" to type.pageTitle,
        "title" to type.title,
        "heading" to type.heading,
        "subheading" to type.subheading,
        "body" to type.body,
        "bodyStrong" to type.bodyStrong,
        "input" to type.input,
        "button" to type.button,
        "small" to type.small,
        "smallStrong" to type.smallStrong,
        "caption" to type.caption,
        "tabLabel" to type.tabLabel,
        "mono" to type.mono,
    )

@Composable
private fun TypeScale(styles: List<Pair<String, TextStyle>>) {
    val colors = LocalZanaColors.current
    val type = LocalZanaType.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        styles.forEach { (name, style) ->
            Text(name, style = type.caption, color = colors.ink3)
            Text("KES 1,240.00", style = style.tabular(), color = colors.ink)
        }
    }
}
