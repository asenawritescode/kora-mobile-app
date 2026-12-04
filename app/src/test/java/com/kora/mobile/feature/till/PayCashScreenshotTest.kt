package com.kora.mobile.feature.till

import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class PayCashScreenshotTest {
    private val currency = Currency("KES", 0)
    private val total = Money(98500)

    @Test
    fun payCashDue() =
        captureLightAndDark("pay-cash__due") {
            PayCash(total, currency, "", {}, {})
        }

    @Test
    fun payCashChange() =
        captureLightAndDark("pay-cash__change") {
            PayCash(total, currency, "100000", {}, {})
        }

    @Test
    fun payCashShort() =
        captureLightAndDark("pay-cash__short") {
            PayCash(total, currency, "900", {}, {})
        }

    @Test
    fun saleDone() =
        captureLightAndDark("sale-done__paid") {
            SaleDone("S-0428", total, Money(1500), currency, {})
        }
}
