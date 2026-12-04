package com.kora.mobile.design.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
class TokensScreenshotTest {
    @Test
    fun recordsSwatchesLightAndDark() {
        captureLightAndDark("tokens__swatches") {
            val dark = isSystemInDarkTheme()
            CompositionLocalProvider(LocalZanaColors provides if (dark) ZanaDarkColors else ZanaLightColors) {
                Swatches()
            }
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/tokens__swatches__${theme}__phone.png").exists())
        }
    }
}

@Composable
private fun Swatches() {
    val c = LocalZanaColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        swatchList(c).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
                row.forEach { (name, color) -> Swatch(name, color, Modifier.weight(1f)) }
                repeat(3 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Swatch(
    name: String,
    color: Color,
    modifier: Modifier,
) {
    val c = LocalZanaColors.current
    val shape = RoundedCornerShape(ZanaRadius.sm)
    Column(modifier = modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(32.dp)
                .border(1.dp, c.line2, shape)
                .background(color, shape),
        )
        Text(name, color = c.ink2, fontSize = 11.sp)
    }
}

private fun swatchList(c: ZanaColors): List<Pair<String, Color>> =
    listOf(
        "surface" to c.surface,
        "paper" to c.paper,
        "surface2" to c.surface2,
        "canvas" to c.canvas,
        "ink" to c.ink,
        "ink2" to c.ink2,
        "ink3" to c.ink3,
        "line" to c.line,
        "lineFaint" to c.lineFaint,
        "line2" to c.line2,
        "lineStrong" to c.lineStrong,
        "lineControl" to c.lineControl,
        "lineFrame" to c.lineFrame,
        "skeleton" to c.skeleton,
        "skeletonHi" to c.skeletonHi,
        "accent" to c.accent,
        "onAccent" to c.onAccent,
        "sel" to c.sel,
        "focusRow" to c.focusRow,
        "action" to c.action,
        "actionBusy" to c.actionBusy,
        "successInk" to c.successInk,
        "successTint" to c.successTint,
        "amberInk" to c.amberInk,
        "amberTint" to c.amberTint,
        "infoInk" to c.infoInk,
        "infoTint" to c.infoTint,
        "red" to c.red,
        "redInk" to c.redInk,
        "redTint" to c.redTint,
        "redWash" to c.redWash,
        "slate" to c.slate,
        "slateTint" to c.slateTint,
    )
