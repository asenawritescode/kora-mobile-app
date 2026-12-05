package com.kora.mobile.feature.till

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class PayCashTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun minorUnitsReadsTypedAmounts() {
        val cases =
            listOf(
                Triple(Currency("USD", 2), "1250.5", 125050L),
                Triple(Currency("USD", 2), "20000", 2000000L),
                Triple(Currency("USD", 2), "5.", 500L),
                Triple(Currency("USD", 2), ".5", 50L),
                Triple(Currency("USD", 0), "985", 985L),
                Triple(Currency("USD", 0), "12.", 12L),
                Triple(Currency("USD", 2), "12.345", null),
                Triple(Currency("USD", 2), "", null),
                Triple(Currency("USD", 2), ".", null),
            )
        for ((currency, typed, minor) in cases) {
            assertEquals("$typed in $currency", minor, currency.minorUnits(typed)?.minor)
        }
        assertNull(Currency("USD", 2).minorUnits("abc"))
    }

    @Test
    fun takeCashWaitsForEnoughCash() {
        val currency = Currency("KES", 0)
        var taken = 0
        rule.setContent {
            ZanaTheme(dark = false) {
                PayCash(
                    total = Money(98500),
                    currency = currency,
                    cashGiven = "900",
                    onCashGivenChange = {},
                    onTakeCash = { taken++ },
                )
            }
        }
        rule.onNodeWithText("Confirm cash payment").assertIsNotEnabled()
    }

    @Test
    fun takeCashRecordsOnceTheCashCoversTheTotal() {
        var taken = 0
        rule.setContent {
            ZanaTheme(dark = false) {
                PayCash(
                    total = Money(98500),
                    currency = Currency("KES", 0),
                    cashGiven = "100000",
                    onCashGivenChange = {},
                    onTakeCash = { taken++ },
                )
            }
        }
        rule.onNodeWithText("Change").assertExists()
        rule.onNodeWithText("Confirm cash payment").assertIsEnabled().performClick()
        assertEquals(1, taken)
    }

    @Test
    fun aRefusalShowsTheEnginesTextAboveTakeCash() {
        rule.setContent {
            ZanaTheme(dark = false) {
                PayCash(
                    total = Money(98500),
                    currency = Currency("KES", 0),
                    cashGiven = "100000",
                    onCashGivenChange = {},
                    onTakeCash = {},
                    problem = SaleProblem.Refused("This till is not open for sales."),
                )
            }
        }
        rule.onNodeWithText("This till is not open for sales.", substring = true).assertIsDisplayed()
    }

    @Test
    fun withoutAProblemNoAlertShows() {
        rule.setContent {
            ZanaTheme(dark = false) {
                PayCash(Money(98500), Currency("KES", 0), "100000", {}, {})
            }
        }
        rule.onNodeWithText("Sale not saved", substring = true).assertDoesNotExist()
    }
}
