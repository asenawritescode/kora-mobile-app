package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
class ZanaChipScreenshotTest {
    @Test
    fun recordsChipStatesLightAndDark() {
        captureLightAndDark("chip__states") {
            Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
                Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
                    ZanaChip(label = "All", selected = true, onClick = {}, count = "48")
                    ZanaChip(label = "Owes money", selected = false, onClick = {}, count = "7")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
                    ZanaChip(label = "Wholesale", selected = false, onClick = {})
                    ZanaChip(label = "Retail", selected = true, onClick = {})
                }
                ZanaRemovableChip(
                    label = "Owes is more than KES 1,000",
                    removeLabel = "Remove filter",
                    onRemove = {},
                )
            }
        }
    }
}
