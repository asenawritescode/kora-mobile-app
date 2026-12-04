package com.kora.mobile.frame

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.domain.FrameModel
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaNavigationBarScreenshotTest {
    private fun frame(
        name: String,
        model: FrameModel,
        current: String?,
        fab: Boolean,
    ) = captureLightAndDark(name) {
        Scaffold(
            bottomBar = { ZanaNavigationBar(model.tabs, current, onTab = {}, onMenu = {}) },
            floatingActionButton = { if (fab) NewFab(onClick = {}) },
        ) { padding -> Box(Modifier.fillMaxSize().padding(padding)) }
    }

    @Test
    fun navBarOwner() = frame("nav-bar__owner", NavigationFixtures.tillShop, current = null, fab = false)

    @Test
    fun navBarCashier() =
        frame("nav-bar__cashier", NavigationFixtures.tillShop, current = "/workspace/till", fab = false)

    @Test
    fun navBarApprovalsCount() =
        frame("nav-bar__approvals-count", NavigationFixtures.tillShop, current = "/workspace/requests", fab = false)

    @Test
    fun navBarWithFab() =
        frame("nav-bar__with-fab", NavigationFixtures.noTillShop, current = "/workspace/item", fab = true)
}
