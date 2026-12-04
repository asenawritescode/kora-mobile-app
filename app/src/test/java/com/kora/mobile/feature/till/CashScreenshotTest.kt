package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.LocalStaticSpinner
import com.kora.mobile.design.components.SCRIM_ALPHA
import com.kora.mobile.design.components.ZanaSheetPanel
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.till.Direction
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** WS-Till `till-menu` and `pay-out`, light and dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class CashScreenshotTest {
    private val actions = CashMovementActions({}, {}, {}, {}, {}, {})

    private val payOut =
        CashMovementUiState(
            currency = TillFixtures.currency,
            directions = listOf(Direction.Out, Direction.In),
            direction = Direction.Out,
            reasons = listOf("Stock purchase", "Transport", "Wages", "Owner took cash", "Other"),
            takesNote = true,
            reason = "Transport",
            amount = "500",
            note = "Boda to collect stock",
        )

    @Test fun tillMenu() =
        record("till__till-menu") {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    TillHeader(connection = TillConnection.Online, onBack = {}, onMenu = {})
                    Box(Modifier.weight(1f).fillMaxSize().background(ZanaTheme.colors.surface))
                }
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA)))
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = ZanaRadius.sheet, topEnd = ZanaRadius.sheet))
                        .background(ZanaTheme.colors.paper),
                ) {
                    val summary = TillMenuSummary("07:58", "Joseph K.", "KES 2,000")
                    ZanaSheetPanel(
                        title = "Shift open since 07:58",
                        closeLabel = "Close menu",
                        onClose = {},
                    ) {
                        val items = TillMenuItem.entries - TillMenuItem.Waiting
                        TillMenuContent(summary, items, TillMenuActions(onDismiss = {}))
                    }
                }
            }
        }

    @Test fun payOut() = record("till__pay-out") { CashPage(payOut) }

    @Test fun payIn() =
        record("till__pay-in") {
            CashPage(
                payOut.copy(
                    direction = Direction.In,
                    reasons = listOf("Change from the bank", "Owner added cash", "Other"),
                    reason = "Change from the bank",
                    amount = "1200",
                    note = "",
                ),
            )
        }

    @Test fun payOutRefused() =
        record("till__pay-out-refused") {
            CashPage(
                payOut.copy(amount = "5000", problem = CashProblem.Refused("Pay-outs over KES 1,000 are not allowed.")),
            )
        }

    @Test fun payOutErrors() =
        record("till__pay-out-errors") {
            CashPage(payOut.copy(amount = "", reason = null, amountError = true, reasonError = true))
        }

    @Test fun payOutOffline() =
        record("till__pay-out-offline") { CashPage(payOut.copy(problem = CashProblem.NeedsConnection)) }

    @Composable
    private fun CashPage(state: CashMovementUiState) =
        Column(Modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
            TillHeader(connection = TillConnection.Online, onBack = {})
            CashMovement(state, actions, Modifier.weight(1f))
        }

    private fun record(
        name: String,
        content: @Composable () -> Unit,
    ) {
        captureLightAndDark(name) { CompositionLocalProvider(LocalStaticSpinner provides true) { content() } }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").length() > 0)
        }
    }
}
