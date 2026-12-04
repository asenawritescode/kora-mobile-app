package com.kora.mobile.design.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Board sizes of the refund page (WS-Till `refund`) that no shared token covers. Touch targets stay 48 dp. */
object ZanaRefundSize {
    /** The receipt number field (board: 52 px high). */
    val searchHeight: Dp = 52.dp

    /** One line of the items to refund (board: min height 52 px). */
    val lineHeight: Dp = 52.dp

    /** Space under the last control of the page (board: 40 px). */
    val pageBottom: Dp = 40.dp
}
