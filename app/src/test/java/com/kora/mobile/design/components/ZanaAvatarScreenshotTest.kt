package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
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
class ZanaAvatarScreenshotTest {
    @Test
    fun recordsAvatarSizesAndFillsLightAndDark() {
        captureLightAndDark("avatar__sizes") {
            Column(
                modifier = Modifier.padding(ZanaSpace.l),
                verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ZanaAvatarSize.entries.forEach { size ->
                        ZanaAvatar(name = "Mama Njeri", size = size)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m)) {
                    listOf("Asha Brian", "Mercy Otieno", "Akinyi Halima", "Kevin Peter").forEach { name ->
                        ZanaAvatar(name = name, size = ZanaAvatarSize.Large)
                    }
                }
            }
        }
    }
}
