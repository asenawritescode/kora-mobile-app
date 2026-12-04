package com.kora.mobile.design.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.theme.LocalZanaColors
import com.kora.mobile.design.theme.ZanaDarkColors
import com.kora.mobile.design.theme.ZanaLightColors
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
class ZanaMarkScreenshotTest {
    @Test
    fun recordsMarkAtThreeSizesLightAndDark() {
        captureLightAndDark("zana-mark__sizes") {
            val colors = if (isSystemInDarkTheme()) ZanaDarkColors else ZanaLightColors
            CompositionLocalProvider(LocalZanaColors provides colors) {
                Row(
                    modifier = Modifier.padding(ZanaSpace.l),
                    horizontalArrangement = Arrangement.spacedBy(ZanaSpace.l),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ZanaMark(24.dp)
                    ZanaMark(32.dp)
                    ZanaMark(56.dp)
                }
            }
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/zana-mark__sizes__${theme}__phone.png").exists())
        }
    }
}
