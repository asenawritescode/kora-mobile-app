package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.SCRIM_ALPHA
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.ZanaTillSize
import com.kora.mobile.domain.till.Cart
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
class TillSaleScreenshotTest {
    @Test
    fun recordsEmpty() = record("till__empty") { TillPage(lines = emptyList()) }

    @Test
    fun recordsCart() = record("till__cart") { TillPage(lines = TillSaleFixtures.cartLines) }

    @Test
    fun recordsSheet() =
        record("till__sheet") {
            TillPage(lines = TillSaleFixtures.cartLines, sheet = TillSaleFixtures.sheet())
        }

    @Test
    fun recordsStockError() =
        record("till__stock-error") {
            TillPage(
                lines = TillSaleFixtures.stockErrorLines,
                sheet = TillSaleFixtures.sheet(lines = TillSaleFixtures.stockErrorLines),
            )
        }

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

/** Header, an empty stand-in for the finder, the sale bar, and the sheet over them when [sheet] is given. */
@Composable
private fun TillPage(
    lines: List<SaleLineView>,
    sheet: SaleSheetState? = null,
) {
    val cart = lines.fold(Cart()) { cart, view -> cart.add(view.line.itemKey, view.line.unitPrice, view.line.quantity) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TillHeader(connection = TillConnection.Online, onBack = {})
            Box(Modifier.weight(1f).fillMaxSize().background(ZanaTheme.colors.surface))
            if (sheet == null) {
                SaleBar(cart.itemCount, cart.total, TillSaleFixtures.currency, onReview = {})
            }
        }
        if (sheet != null) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA)))
            SaleSheetPanel(
                state = sheet,
                actions = TillSaleFixtures.noActions(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(top = ZanaTillSize.sheetInset),
            )
        }
    }
}
