package com.kora.mobile.design.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Board sizes of the till (WS-Till, WS-POS-Search) that no shared token covers. Touch targets stay 48 dp. */
object ZanaTillSize {
    /** Till header row height (board: 52 px). */
    val headerHeight: Dp = 52.dp

    /** The Online / Offline chip in the till header (board: 26 px high). */
    val connectionChip: Dp = 26.dp

    /** Space between the status dot and the word in the connection chip (board: 6 px). */
    val chipGap: Dp = 6.dp

    /** Gap between the rows of the sale sheet footer (board: 6 px). */
    val footerGap: Dp = 6.dp

    /** Drawn box of the till menu button and the Hold button inside their 48 dp touch area (board: 36 px). */
    val outlinedControl: Dp = 36.dp

    /** Gap between the phone sheet's top edge and the top of the till (board: inset 48 px). */
    val sheetInset: Dp = 48.dp

    /** The ink sale bar's height (board: 52 px). */
    val saleBarHeight: Dp = 52.dp

    /** The ink sale bar's corner radius (board: 14 px). */
    val saleBarRadius: Dp = 14.dp

    /** Vertical padding of the strip that holds the sale bar (board: 10 px). */
    val saleBarStripPadding: Dp = 10.dp

    /** Shadow under the sale bar (board: 0 10px 24px). */
    val saleBarShadow: Dp = 12.dp

    /** The "Close till and end shift" row of the till menu (board: 52 px; other rows are 48). */
    val menuCloseRow: Dp = 52.dp

    /** Widest column of the held-sales list (board: 600 px). */
    val heldColumn: Dp = 600.dp

    /** Vertical padding inside the empty held-sales box (board: 40 px). */
    val heldEmptyVertical: Dp = 40.dp

    /** Horizontal padding inside the empty held-sales box (board: 20 px). */
    val heldEmptyHorizontal: Dp = 20.dp

    /** Take payment button height (board: 52 px). */
    val takePayment: Dp = 52.dp
}

/** Text of the Take payment button (board: 17 px, weight 600). */
fun ZanaType.withTakePaymentText(): ZanaType = copy(button = button.copy(fontSize = 17.sp))
