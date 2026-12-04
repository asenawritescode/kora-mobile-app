package com.kora.mobile.feature.till

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.LocalStaticSpinner
import com.kora.mobile.frame.ZanaTopBar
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
class OpenTillScreenshotTest {
    private val actions = OpenTillActions({}, {}, {}, {})

    private val base =
        OpenTillUiState(
            currency = TillFixtures.currency,
            clock = "Wed 18 Nov, 07:58",
            cashierName = "Joseph K.",
            counters = listOf(CounterOption("REG-1", "Counter 1", emptyMap())),
            counterId = "REG-1",
            lastClose = LastClose("Mary W.", ClosedWhen.LastNight("21:04"), "KES 2,000"),
            amount = "2000",
        )

    @Composable
    private fun Page(state: OpenTillUiState) =
        Column {
            ZanaTopBar(title = "Till", onBack = {})
            OpenTill(state, actions)
        }

    private fun record(
        state: String,
        ui: OpenTillUiState,
    ) {
        captureLightAndDark("till__$state") {
            CompositionLocalProvider(LocalStaticSpinner provides true) { Page(ui) }
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/till__${state}__${theme}__phone.png").length() > 0)
        }
    }

    @Test fun openTill() = record("open-till", base)

    @Test fun openTillNoName() =
        record("open-till-no-name", base.copy(lastClose = base.lastClose?.copy(cashierName = null), cashierName = null))

    @Test fun openTillBusy() = record("open-till-busy", base.copy(busy = true))

    @Test fun openTillWaiting() = record("open-till-waiting", base.copy(problem = OpenTillProblem.Waiting))
}
