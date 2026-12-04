package com.kora.mobile.domain.till

/**
 * A quantity typed in front of a search, read as Studio reads it: "3 sugar 2" is quantity 3 and query "sugar 2".
 * A leading 1 to 3 digit number (no leading zero) followed by words is a quantity. A bare number stays the query,
 * because it is a code or barcode.
 */
data class QuantityQuery(
    val quantity: Int?,
    val query: String,
) {
    companion object {
        private val quantityThenWords = Regex("""^([1-9]\d{0,2})\s+(.+)$""")

        fun parse(text: String): QuantityQuery {
            val trimmed = text.trim()
            val match =
                quantityThenWords.find(trimmed)
                    ?: return QuantityQuery(quantity = null, query = trimmed)
            return QuantityQuery(quantity = match.groupValues[1].toInt(), query = match.groupValues[2])
        }
    }
}
