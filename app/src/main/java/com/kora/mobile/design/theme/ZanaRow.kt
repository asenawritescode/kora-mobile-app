package com.kora.mobile.design.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Menu and profile list rows (board: 18 px icon, 10 px gap and inset, 14 px regular text). */
object ZanaRow {
    val icon: Dp = 18.dp
    val gap: Dp = 10.dp
    val inset: Dp = 10.dp
}

/** Regular-weight 14 sp text of a menu or profile row. */
val ZanaType.row: TextStyle get() = button.copy(fontWeight = FontWeight.Normal)
