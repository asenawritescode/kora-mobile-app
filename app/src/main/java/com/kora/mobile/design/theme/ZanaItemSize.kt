package com.kora.mobile.design.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Sizes of the item finder boards (WS-POS-Search): tiles, rows and the add button. */
object ZanaItemSize {
    /** Smallest favourite tile (board: 84 px). */
    val tileMin: Dp = 84.dp

    /** Smallest row of a result, recent or category list (board: 56 px). */
    val rowMin: Dp = 56.dp

    /** Visible square of the add button inside a row (board: 36 px); the row is the touch target. */
    val addButton: Dp = 36.dp

    /** Smallest category card (board: 64 px). */
    val categoryMin: Dp = 64.dp

    /** Vertical padding of a row (board: 6 px). */
    val rowPadding: Dp = 6.dp

    /** Side padding of the count badge (board: 6 px). */
    val badgePadding: Dp = 6.dp

    /** Count badge on a favourite tile (board: 22 px, min width 22). */
    val countBadge: Dp = 22.dp
}

/** The 12 px regular line under a name on the item boards: size line, detail line, counts. */
fun ZanaType.note(): TextStyle = caption.copy(fontWeight = FontWeight.Normal)
