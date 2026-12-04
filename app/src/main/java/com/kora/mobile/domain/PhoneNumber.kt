package com.kora.mobile.domain

private const val DIGITS = "0123456789"

/**
 * How one country writes its phone numbers: the international dial code without "+", the trunk prefix a
 * local number starts with ("" when there is none) and how many digits follow the code.
 * Nothing here names a country; the workspace supplies the values.
 */
data class PhoneCountry(
    val dialCode: String,
    val trunkPrefix: String,
    val nationalDigits: Int,
) {
    init {
        require(dialCode.isNotEmpty() && dialCode.all { it in DIGITS }) { "dial code must be digits" }
        require(trunkPrefix.all { it in DIGITS }) { "trunk prefix must be digits" }
        require(nationalDigits > 0) { "national digits must be positive" }
    }
}

/** A phone number in the international form, "+" followed by the dial code and the national digits. */
@JvmInline
value class PhoneNumber private constructor(
    val international: String,
) {
    /** The digits after the dial code, as a person would type them without the trunk prefix. */
    fun national(country: PhoneCountry): String = international.removePrefix("+${country.dialCode}")

    companion object {
        private const val SEPARATORS = " -.()"

        /**
         * Reads [raw] as a number of [country]. Accepts the local form (trunk prefix then the national digits),
         * the national digits alone, and the international form with or without the trunk prefix after the
         * code. Spaces, dashes, dots and brackets are ignored. Returns null when the digits do not fit.
         */
        fun parse(
            raw: String,
            country: PhoneCountry,
        ): PhoneNumber? {
            val compact = raw.filterNot { it in SEPARATORS }
            val withoutCode =
                if (compact.startsWith("+")) {
                    compact.drop(1).takeIf { it.startsWith(country.dialCode) }?.drop(country.dialCode.length)
                } else {
                    compact
                }
            val national = withoutCode?.removePrefix(country.trunkPrefix) ?: return null
            if (national.length != country.nationalDigits || !national.all { it in DIGITS }) return null
            return PhoneNumber("+${country.dialCode}$national")
        }
    }
}
