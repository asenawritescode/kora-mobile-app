package com.kora.mobile.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.PhoneCountry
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
class ZanaMoneyPhoneFieldScreenshotTest {
    private val currency = Currency("USD", 2)
    private val country = PhoneCountry(dialCode = "44", trunkPrefix = "0", nationalDigits = 9)

    private fun record(
        name: String,
        content: @Composable () -> Unit,
    ) {
        captureLightAndDark(name) {
            Column(
                modifier = Modifier.padding(ZanaSpace.l),
                verticalArrangement = Arrangement.spacedBy(ZanaSpace.l),
            ) { content() }
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").exists())
        }
    }

    @Test
    fun recordsMoneyStates() =
        record("money-input__states") {
            ZanaMoneyField("", {}, "Cash given", currency, marker = ZanaFieldMarker.Required, placeholder = "0.00")
            ZanaMoneyField("1250.50", {}, "Cash given", currency, marker = ZanaFieldMarker.Required)
            ZanaMoneyField(
                "0.",
                {},
                "Cash given",
                currency,
                error = "Enter an amount, like 20,000.",
            )
        }

    @Test
    fun recordsPhoneStates() =
        record("phone-input__states") {
            ZanaPhoneField("712345678", {}, "Phone", country, marker = ZanaFieldMarker.Optional)
            ZanaPhoneField("12", {}, "Phone", country, error = "Enter a full phone number.")
        }
}
