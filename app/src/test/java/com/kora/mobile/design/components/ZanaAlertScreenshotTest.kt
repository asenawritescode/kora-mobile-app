package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
class ZanaAlertScreenshotTest {
    @Test
    fun recordsFourTones() {
        captureLightAndDark("alert__tones") {
            Column(
                modifier = Modifier.padding(ZanaSpace.l),
                verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
            ) {
                ZanaAlert("Sale not saved.", "Check the amount and try again.", tone = ZanaAlertTone.Danger)
                ZanaAlert("Over the limit.", "Upgrade to add more records.", tone = ZanaAlertTone.Warning)
                ZanaAlert("Sync is paused.", "It resumes when you are online.", tone = ZanaAlertTone.Info)
                ZanaAlert("Back online.", "3 sales sent.", tone = ZanaAlertTone.Success)
            }
        }
        assertRecorded("alert__tones")
    }

    @Test
    fun recordsOfflineBannerWithAction() {
        captureLightAndDark("alert__offline") {
            Column(modifier = Modifier.padding(ZanaSpace.l)) {
                ZanaAlert(
                    title = "You’re offline.",
                    message = "3 sales are waiting on this phone. Last synced 11:20.",
                    tone = ZanaAlertTone.Warning,
                    icon = Icons.Outlined.WifiOff,
                    announce = true,
                    action = { OutlinedButton(onClick = {}) { Text("Try now") } },
                )
            }
        }
        assertRecorded("alert__offline")
    }

    private fun assertRecorded(name: String) {
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
        }
    }
}
