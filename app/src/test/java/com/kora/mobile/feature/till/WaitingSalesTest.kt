package com.kora.mobile.feature.till

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.kora.mobile.design.components.ZanaSyncState
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WaitingSalesTest {
    @get:Rule
    val rule = createComposeRule()

    private val currency = Currency("KES", 0)

    private val sales =
        listOf(
            WaitingSale("S-0431", Money(1240), currency, ZanaSyncState.Waiting),
            WaitingSale("S-0430", Money(460), currency, ZanaSyncState.Waiting),
            WaitingSale("S-0428", Money(980), currency, ZanaSyncState.Sent),
        )

    @Test
    fun eachSaleShowsItsNumberAmountAndMarker() {
        rule.setContent { ZanaTheme(dark = false) { WaitingSales(sales) } }
        for (sale in sales) {
            rule.onNodeWithText(sale.number).assertExists()
            rule.onNodeWithText(sale.amount.format(currency)).assertExists()
        }
        rule.onAllNodesWithText("Waiting").assertCountEquals(2)
        rule.onAllNodesWithText("Sent").assertCountEquals(1)
    }
}
