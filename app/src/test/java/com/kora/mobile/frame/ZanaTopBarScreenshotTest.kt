package com.kora.mobile.frame

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.ZanaAvatar
import com.kora.mobile.design.components.ZanaAvatarSize
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.theme.ZanaSize
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaTopBarScreenshotTest {
    @Test
    fun recordsRootPushedAndUnreadStatesLightAndDark() {
        captureLightAndDark("top-bar__root") {
            ZanaTopBar(
                title = "Customers",
                actions = {
                    bell(unread = false)
                    profile()
                },
            )
        }
        captureLightAndDark("top-bar__pushed") {
            ZanaTopBar(title = "Peter Kariuki", onBack = {}, actions = { profile() })
        }
        captureLightAndDark("top-bar__unread") {
            ZanaTopBar(
                title = "Customers",
                actions = {
                    bell(unread = true)
                    profile()
                },
            )
        }
    }

    @Composable
    private fun bell(unread: Boolean) {
        ZanaIconButton(
            icon = Icons.Outlined.Notifications,
            contentDescription = if (unread) "Notifications, unread" else "Notifications",
            onClick = {},
            unread = unread,
        )
    }

    @Composable
    private fun profile() {
        Box(
            modifier =
                Modifier
                    .size(ZanaSize.touch)
                    .clickable(onClick = {})
                    .semantics {
                        role = Role.Button
                        contentDescription = "Profile"
                    },
            contentAlignment = Alignment.Center,
        ) {
            ZanaAvatar(name = "Mama Njeri", size = ZanaAvatarSize.Medium)
        }
    }
}
