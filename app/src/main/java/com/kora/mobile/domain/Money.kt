package com.kora.mobile.domain

import kotlin.math.abs

/**
 * Decimal places and code of one currency, read from workspace settings. Nothing here names a currency. An empty
 * code is [PLAIN]: the workspace currency is unknown, so amounts show as plain numbers.
 */
data class Currency(
    val code: String,
    val decimals: Int,
) {
    init {
        require(code.isEmpty() || code.isNotBlank()) { "currency code is required" }
        require(decimals in 0..MAX_DECIMALS) { "decimals must be 0..$MAX_DECIMALS" }
    }

    companion object {
        private const val MAX_DECIMALS = 3
        private const val PLAIN_DECIMALS = 2

        /** Used while the currency is unknown: two decimals and no code. */
        val PLAIN = Currency("", PLAIN_DECIMALS)
    }
}

/** An amount in minor units (for example cents) of one currency. */
@JvmInline
value class Money(
    val minor: Long,
) {
    operator fun plus(other: Money): Money = Money(minor + other.minor)

    operator fun times(quantity: Int): Money = Money(minor * quantity)

    /** Groups thousands with commas, for example "USD 1,250.50". */
    fun format(currency: Currency): String {
        val divisor = powerOfTen(currency.decimals)
        val whole = abs(minor) / divisor
        val fraction = abs(minor) % divisor
        val wholeText =
            whole
                .toString()
                .reversed()
                .chunked(GROUP_SIZE)
                .joinToString(",")
                .reversed()
        val digits =
            if (currency.decimals == 0) {
                wholeText
            } else {
                "$wholeText.${fraction.toString().padStart(currency.decimals, '0')}"
            }
        val sign = if (minor < 0) "-" else ""
        val prefix = if (currency.code.isEmpty()) "" else "${currency.code} "
        return "$sign$prefix$digits"
    }

    private fun powerOfTen(exponent: Int): Long = (1..exponent).fold(1L) { acc, _ -> acc * DECIMAL_BASE }

    private companion object {
        const val GROUP_SIZE = 3
        const val DECIMAL_BASE = 10L
    }
}
