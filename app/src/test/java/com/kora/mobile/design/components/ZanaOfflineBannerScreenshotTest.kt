package com.kora.mobile.design.components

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
class ZanaOfflineBannerScreenshotTest {
    @Test
    fun recordsOffline() {
        captureLightAndDark("offline-banner__offline") {
            Column(modifier = Modifier.padding(ZanaSpace.l)) {
                ZanaOfflineBanner(
                    connection = ZanaConnection.Offline,
                    offlineTitle = "You’re offline.",
                    offlineMessage = "3 sales are waiting on this phone. Last synced 11:20.",
                    backOnlineTitle = "Back online.",
                    backOnlineMessage = "3 sales sent.",
                    tryNowLabel = "Try now",
                )
            }
        }
        assertRecorded("offline-banner__offline")
    }

    @Test
    fun recordsBackOnline() {
        captureLightAndDark("offline-banner__back-online") {
            Column(modifier = Modifier.padding(ZanaSpace.l)) {
                ZanaOfflineBanner(
                    connection = ZanaConnection.BackOnline,
                    offlineTitle = "You’re offline.",
                    offlineMessage = "3 sales are waiting on this phone. Last synced 11:20.",
                    backOnlineTitle = "Back online.",
                    backOnlineMessage = "3 sales sent.",
                    tryNowLabel = "Try now",
                )
            }
        }
        assertRecorded("offline-banner__back-online")
    }

    private fun assertRecorded(name: String) {
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
        }
    }
}
