package com.kora.mobile.domain

private val CURRENCY_CODE = Regex("[A-Z]{3}")

/**
 * The workspace currency from the Engine's site settings (`currency`, `currency_precision`).
 * Returns null, so callers show plain numbers, when the code is not three upper-case letters or the decimals are
 * missing or outside the range [Currency] accepts. No currency is ever assumed.
 */
fun currencyFromSettings(
    code: String,
    decimals: Int?,
): Currency? {
    if (decimals == null || !CURRENCY_CODE.matches(code)) return null
    return runCatching { Currency(code, decimals) }.getOrNull()
}
