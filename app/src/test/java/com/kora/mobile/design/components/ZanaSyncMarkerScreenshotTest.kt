package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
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
class ZanaSyncMarkerScreenshotTest {
    @Test
    fun recordsBothStates() {
        captureLightAndDark("sync-marker__both") {
            Column(
                modifier = Modifier.padding(ZanaSpace.l),
                verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
            ) {
                ZanaSyncMarker(state = ZanaSyncState.Waiting, label = "Waiting")
                ZanaSyncMarker(state = ZanaSyncState.Sent, label = "Sent")
            }
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/sync-marker__both__${theme}__phone.png").exists())
        }
    }
}
