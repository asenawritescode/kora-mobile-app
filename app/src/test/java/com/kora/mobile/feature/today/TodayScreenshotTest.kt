package com.kora.mobile.feature.today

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
class TodayScreenshotTest {
    private fun capture(
        name: String,
        state: TodayUiState,
    ) = captureLightAndDark("today__$name") {
        TodayScreen(state = state, actions = TodayFixtures.noActions, modifier = Modifier, animated = false)
    }

    @Test fun loadedTillShop() = capture("loaded", TodayFixtures.till)

    @Test fun loadedNoTillShop() = capture("no-till", TodayFixtures.noTill)

    @Test fun caughtUp() = capture("caught-up", TodayFixtures.caughtUp)

    @Test fun loading() = capture("loading", TodayFixtures.loading)

    @Test fun requestsFailed() = capture("requests-failed", TodayFixtures.attentionFailed)

    @Test fun pagesFailed() = capture("pages-failed", TodayFixtures.pagesFailed)

    @Test fun emptyWorkspace() = capture("empty-workspace", TodayFixtures.emptyWorkspace)
}
