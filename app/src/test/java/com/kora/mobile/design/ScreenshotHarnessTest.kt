package com.kora.mobile.design

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
class ScreenshotHarnessTest {
    @Test
    fun capturesLightAndDarkAtPhoneWidth() {
        captureLightAndDark("harness__smoke") {
            Text("Zana", modifier = Modifier.padding(16.dp))
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/harness__smoke__${theme}__phone.png").exists())
        }
    }
}
