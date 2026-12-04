package com.kora.mobile.feature.till

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.kora.mobile.data.SaleNumber
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.domain.Money
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** WS-Till `held-list`: the held sales with rows and a sale open (the swap note), and with none. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class HeldSalesScreenshotTest {
    private val rows =
        listOf(
            HeldSale("S-0425", "07:55 AM", Money(590), "07:55", "Joseph K.", "2 × Unga 2 kg, 2 × Bread 400 g"),
            HeldSale(
                "S-0427",
                "Mama Wambui, back after the bank",
                Money(540),
                "10:12",
                "Joseph K.",
                "1 × Cooking oil 1 L, 4 × Salt 500 g, 1 × Soda 500 ml",
            ),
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

    private fun state(lines: SaleSheetState) =
        TillUiState(
            currency = TestCurrency,
            loading = false,
            finder = FinderState(TestCurrency, shelf = Favourites, favourites = Favourites, scanAvailable = false),
            sale = lines.copy(currency = TestCurrency),
        )

    @Composable
    private fun Screen(
        sales: List<HeldSale>,
        open: SaleSheetState,
    ) {
        val toasts = remember { ZanaSnackbarState() }
        val held = HeldSalesState(TestCurrency, limit = 20, open = true, loading = false, sales = sales)
        TillScreen(state(open), actions, toasts, held = HeldSalesUi(held, HeldSalesActions({}, {}, {}, {}), {}))
    }

    @Test
    fun withRows() =
        record("till__held-list") {
            Screen(rows, TillSaleFixtures.sheet(number = SaleNumber.Assigned("S-0430")))
        }

    @Test
    fun empty() = record("till__held-list-empty") { Screen(emptyList(), TillSaleFixtures.sheet(emptyList(), null)) }

    private fun record(
        name: String,
        content: @Composable () -> Unit,
    ) {
        captureLightAndDark(name, content)
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
        }
    }
}
