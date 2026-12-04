package com.kora.mobile.design.components

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular
import com.kora.mobile.domain.Currency

/**
 * An amount in [currency]: the currency code is the prefix and the figures use tabular spacing. Typing
 * keeps digits and at most one "." with [Currency.decimals] digits after it; commas are ignored so "20,000"
 * reads as 20000. The caller supplies every word, including the hint and the error.
 */
@Composable
fun ZanaMoneyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    currency: Currency,
    modifier: Modifier = Modifier,
    marker: ZanaFieldMarker = ZanaFieldMarker.None,
    hint: String? = null,
    error: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
) {
    ZanaTextField(
        value = value,
        onValueChange = { onValueChange(currency.clampAmount(it)) },
        label = label,
        modifier = modifier,
        marker = marker,
        hint = hint,
        error = error,
        placeholder = placeholder,
        prefix = currency.code.ifEmpty { null },
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = ZanaTheme.type.input.tabular(),
    )
}

/** The text an amount field keeps for [raw]: digits, then one "." and at most [Currency.decimals] digits. */
internal fun Currency.clampAmount(raw: String): String {
    val point = raw.indexOf('.')
    val whole = raw.take(if (point < 0) raw.length else point).filter { it in '0'..'9' }
    if (point < 0 || decimals == 0) return whole
    val fraction = raw.substring(point + 1).filter { it in '0'..'9' }.take(decimals)
    return "$whole.$fraction"
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ZanaMoneyFieldPreview() {
    ZanaTheme(dark = isSystemInDarkTheme()) {
        Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) {
            ZanaMoneyField("1250.5", {}, "Cash given", Currency("USD", 2), marker = ZanaFieldMarker.Required)
            ZanaMoneyField(
                "",
                {},
                "Credit limit",
                Currency("USD", 0),
                error = "Enter an amount, like 20,000.",
            )
        }
    }
}
