package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kora.mobile.data.SaleNumber
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.SCRIM_ALPHA
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.design.theme.ZanaTillSize
import com.kora.mobile.domain.Money
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A phone keyboard's height: what the Pay panel must stay readable above. */
private const val KEYBOARD_DP = 300

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class TillScreenScreenshotTest {
    private val sale = TillSaleFixtures.sheet(number = SaleNumber.Assigned("S-0430"))

    private fun state(
        step: SaleStep = SaleStep.Items,
        lines: SaleSheetState = sale,
        cash: String = "",
        paid: PaidSale? = null,
        problem: SaleProblem? = null,
    ) = TillUiState(
        currency = TestCurrency,
        loading = false,
        finder = FinderState(TestCurrency, shelf = Favourites, favourites = Favourites, scanAvailable = false),
        sale = lines.copy(currency = TestCurrency),
        step = step,
        cashGiven = cash,
        paid = paid,
        problem = problem,
    )

    private val actions =
        TillActions(
            finder = FinderActions(),
            onReview = {},
            onCloseSheet = {},
            onHold = {},
            onSetQuantity = { _, _ -> },
            onRemove = {},
            onTakePayment = {},
            onCashGiven = {},
            onTakeCash = {},
            onNewSale = {},
            onRetry = {},
            onMessageShown = {},
            onBack = {},
        )

    @Test
    fun emptyTill() =
        captureLightAndDark("till-screen__empty") {
            Screen(state(lines = TillSaleFixtures.sheet(emptyList(), null)))
        }

    @Test
    fun saleOpen() = captureLightAndDark("till-screen__cart") { Screen(state()) }

    @Test
    fun cash() = captureLightAndDark("till-screen__pay-cash") { Screen(state(SaleStep.Pay, cash = "1000")) }

    @Test
    fun cashShort() = captureLightAndDark("till-screen__pay-cash-short") { Screen(state(SaleStep.Pay, cash = "500")) }

    @Test
    fun cashRefusedWithKeyboard() =
        captureLightAndDark("till-screen__pay-cash-refused-keyboard") {
            val refused = SaleProblem.Refused("This till is not open for sales. Open the till first.")
            Screen(state(SaleStep.Pay, cash = "1000", problem = refused), keyboard = KEYBOARD_DP.dp)
        }

    @Test
    fun done() =
        captureLightAndDark("till-screen__done") {
            Screen(state(SaleStep.Done, paid = PaidSale("S-0430", Money(985), Money(15))))
        }

    /** The till over its sheet, drawn in place: a sheet window is not part of the captured composition. */
    @Composable
    private fun Screen(
        state: TillUiState,
        keyboard: Dp = 0.dp,
    ) {
        val toasts = remember { ZanaSnackbarState() }
        Box(Modifier.fillMaxSize()) {
            TillScreen(state.copy(step = SaleStep.Items), actions, toasts)
            if (state.step != SaleStep.Items) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA)))
                TillSheetPanel(
                    state,
                    actions,
                    Modifier.align(Alignment.BottomCenter).padding(top = ZanaTillSize.sheetInset, bottom = keyboard),
                )
            }
        }
    }
}
