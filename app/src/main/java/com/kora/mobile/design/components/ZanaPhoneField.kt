package com.kora.mobile.design.components

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.PhoneCountry
import com.kora.mobile.domain.PhoneNumber

/**
 * A phone number of [country], shown with its dial code as the prefix. The field holds the national digits.
 * When the field loses focus, a number the person typed in any accepted form (local, national or
 * international) is rewritten to the national digits; use [PhoneNumber.parse] to get the full number to store.
 */
@Composable
fun ZanaPhoneField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    country: PhoneCountry,
    modifier: Modifier = Modifier,
    marker: ZanaFieldMarker = ZanaFieldMarker.None,
    hint: String? = null,
    error: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
) {
    ZanaTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier =
            modifier.onFocusChanged { state ->
                if (!state.hasFocus) {
                    PhoneNumber.parse(value, country)?.let { onValueChange(it.national(country)) }
                }
            },
        marker = marker,
        hint = hint,
        error = error,
        placeholder = placeholder,
        prefix = "+${country.dialCode}",
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
    )
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ZanaPhoneFieldPreview() {
    ZanaTheme(dark = isSystemInDarkTheme()) {
        Column(Modifier.padding(ZanaSpace.l), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) {
            ZanaPhoneField("712345678", {}, "Phone", PhoneCountry("44", "0", 9), marker = ZanaFieldMarker.Optional)
            ZanaPhoneField(
                "12",
                {},
                "Phone",
                PhoneCountry("44", "0", 9),
                error = "Enter a full phone number.",
            )
        }
    }
}
