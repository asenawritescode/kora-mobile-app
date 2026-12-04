package com.kora.mobile.design.components

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.PhoneCountry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class ZanaMoneyPhoneFieldBehaviourTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun amountKeepsDigitsAndTheDecimalLimit() {
        val cases =
            listOf(
                Triple(Currency("USD", 2), "1,250.504", "1250.50"),
                Triple(Currency("USD", 2), "20,000", "20000"),
                Triple(Currency("USD", 2), "5.", "5."),
                Triple(Currency("USD", 2), "1.2.3", "1.23"),
                Triple(Currency("USD", 0), "12.75", "12"),
                Triple(Currency("USD", 2), "abc", ""),
            )
        for ((currency, typed, kept) in cases) {
            assertEquals("$typed in $currency", kept, currency.clampAmount(typed))
        }
    }

    @Test
    fun everyFieldIsAtLeast48DpTall() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaMoneyField("", {}, "Cash given", Currency("USD", 2))
            }
        }
        rule.onNode(hasSetTextAction()).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun phoneFieldExposesLabelAndErrorToTalkBack() {
        rule.setContent {
            ZanaTheme(dark = false) {
                ZanaPhoneField(
                    "12",
                    {},
                    "Phone",
                    PhoneCountry("44", "0", 9),
                    marker = ZanaFieldMarker.Required,
                    error = "Enter a full phone number.",
                )
            }
        }
        rule.onNode(hasSetTextAction()).assertIsDisplayed()
        val node = rule.onNode(hasSetTextAction()).fetchSemanticsNode()
        val spoken = node.config.getOrNull(SemanticsProperties.Text)
        assertTrue(spoken.orEmpty().any { it.text.contains("Phone (required)") })
        assertTrue(spoken.orEmpty().any { it.text.contains("Enter a full phone number.") })
    }
}
