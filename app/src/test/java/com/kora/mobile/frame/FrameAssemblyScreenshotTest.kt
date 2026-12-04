package com.kora.mobile.frame

import androidx.compose.runtime.Composable
import androidx.navigation.compose.rememberNavController
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.ModuleSource
import com.kora.mobile.domain.NavigationInput
import com.kora.mobile.domain.NavigationModel
import com.kora.mobile.domain.ScreenSource
import com.kora.mobile.navigation.FramePages
import com.kora.mobile.navigation.Till
import com.kora.mobile.navigation.Today
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class FrameAssemblyScreenshotTest {
    /** A person whose navigation holds one till and nothing else. */
    private val cashierModel: FrameModel =
        NavigationModel.build(
            NavigationInput(
                modules = listOf(ModuleSource("tenant.sales", "Sales", emptyList())),
                views = listOf(ScreenSource("till", "Till", "/till", "register", "tenant.sales", icon = "cart")),
            ),
        )

    @Composable
    private fun Frame(
        model: FrameModel,
        start: Any,
    ) = FrameScaffold(
        model = model,
        navController = rememberNavController(),
        startDestination = start,
        creatable = emptySet(),
        hasUnread = true,
        onCheckCreate = {},
        pages = FramePages(),
    )

    @Test
    fun ownerOnToday() = captureLightAndDark("frame__owner") { Frame(NavigationFixtures.tillShop, Today) }

    @Test
    fun cashierOnTheTill() = captureLightAndDark("frame__cashier") { Frame(cashierModel, Till("/workspace/till")) }
}
