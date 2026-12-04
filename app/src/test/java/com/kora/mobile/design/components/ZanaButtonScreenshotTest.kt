package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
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
class ZanaButtonScreenshotTest {
    @Test
    fun recordsEveryVariantBusyAndIconButtons() {
        captureLightAndDark("button__variants") {
            CompositionLocalProvider(LocalStaticSpinner provides true) {
                Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.m)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m)) {
                        ZanaButton("Save changes", onClick = {})
                        ZanaButton("Cancel", onClick = {}, variant = ZanaButtonVariant.Secondary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m)) {
                        ZanaButton(
                            label = "Add a filter",
                            onClick = {},
                            variant = ZanaButtonVariant.Quiet,
                            icon = Icons.Outlined.Add,
                        )
                        ZanaButton("Delete view", onClick = {}, variant = ZanaButtonVariant.DangerQuiet)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m)) {
                        ZanaButton("Delete 3 customers", onClick = {}, variant = ZanaButtonVariant.Danger)
                        ZanaButton("Save changes", onClick = {}, busy = true, busyLabel = "Saving...")
                    }
                    ZanaButton("Charge", onClick = {}, fullWidth = true)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ZanaIconButton(Icons.Outlined.Notifications, "Notifications", onClick = {})
                        ZanaIconButton(
                            icon = Icons.Outlined.Notifications,
                            contentDescription = "Notifications, 3 unread",
                            onClick = {},
                            unread = true,
                        )
                    }
                }
            }
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/button__variants__${theme}__phone.png").exists())
        }
    }
}
