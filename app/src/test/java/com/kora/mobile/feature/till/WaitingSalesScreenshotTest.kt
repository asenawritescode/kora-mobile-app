package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.SCRIM_ALPHA
import com.kora.mobile.design.components.ZanaSheetPanel
import com.kora.mobile.design.components.ZanaSyncState
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** WS-States `all`: the saved sales with their markers, in the sheet the offline banner and the till menu open. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class WaitingSalesScreenshotTest {
    private val kes = Currency("KES", 0)

    private val rows =
        listOf(
            WaitingSale("S-0431", Money(1240), kes, ZanaSyncState.Waiting),
            WaitingSale("S-0430", Money(460), kes, ZanaSyncState.Waiting),
            WaitingSale(null, null, kes, ZanaSyncState.Waiting),
            WaitingSale("S-0429", Money(3450), kes, ZanaSyncState.Failed),
            WaitingSale("S-0428", Money(980), kes, ZanaSyncState.Sent),
        )

    @Composable
    private fun Sheet(sales: List<WaitingSale>) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA))) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = ZanaRadius.sheet, topEnd = ZanaRadius.sheet))
                    .background(ZanaTheme.colors.paper),
            ) {
                ZanaSheetPanel(title = "Waiting to send", closeLabel = "Close list", onClose = {}) {
                    WaitingSalesBody(sales)
                }
            }
        }
    }

    @Test
    fun waitingSentAndFailed() = record("waiting-sales__all") { Sheet(rows) }

    @Test
    fun nothingWaiting() = record("waiting-sales__empty") { Sheet(emptyList()) }

    @Test
    fun tillMenuWithTheWaitingRow() =
        record("till__menu-waiting") {
            Box(Modifier.fillMaxWidth().background(ZanaTheme.colors.paper)) {
                ZanaSheetPanel(title = "Shift open since 07:58", closeLabel = "Close menu", onClose = {}) {
                    val summary = TillMenuSummary("07:58", "Joseph K.", "KES 2,000")
                    val items = TillMenuItem.entries
                    TillMenuContent(summary, items, TillMenuActions(onDismiss = {}), waitingCount = 4)
                }
            }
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
