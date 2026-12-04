package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.theme.ZanaSpace
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaBadgeScreenshotTest {
    @Test
    fun recordsBadgeTonesLightAndDark() {
        captureLightAndDark("badge__tones") {
            Row(
                modifier = Modifier.padding(ZanaSpace.l),
                horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
            ) {
                ZanaBadge(text = "Draft")
                ZanaBadge(text = "Sent", tone = ZanaBadgeTone.Info)
                ZanaBadge(text = "Paid", tone = ZanaBadgeTone.Success)
                ZanaBadge(text = "Due soon", tone = ZanaBadgeTone.Warning)
                ZanaBadge(text = "Overdue", tone = ZanaBadgeTone.Danger)
            }
        }
    }
}
