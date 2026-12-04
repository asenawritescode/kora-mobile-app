package com.kora.mobile.frame

import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.theme.ZanaThemeMode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ProfileScreenshotTest {
    @Test
    fun recordsDefaultProfileLightAndDark() {
        captureLightAndDark("profile__default") {
            ProfilePage(
                state =
                    ProfileUiState(
                        name = "Amina Wanjiru",
                        email = "amXX@njeritraders.co.ke",
                        role = "Owner",
                        themeMode = ZanaThemeMode.System,
                    ),
                onThemeSelect = {},
                onHelp = {},
                onSignOut = {},
            )
        }
    }
}
