package com.kora.mobile.frame

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class MenuPageScreenshotTest {
    private fun capture(
        name: String,
        case: String,
    ) {
        val frame = MenuFixtures.frame(case)
        captureLightAndDark(name) {
            MenuPage(
                model = frame,
                workspaceName = "Mama Njeri Duka",
                onOpen = {},
                onOpenProfile = {},
                onClose = {},
                onSwitchWorkspace = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    @Test
    fun menuOwnerLightAndDark() = capture("menu__owner", "owner")

    @Test
    fun menuCashierLightAndDark() = capture("menu__cashier", "cashier")

    @Test
    fun menuManyModulesLightAndDark() = capture("menu__many-modules", "many_modules")
}
