package com.kora.mobile.domain.records

import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.model.FieldSchema
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale

/** What a person reads for one stored field value. */
sealed interface Shown {
    data class Text(
        val text: String,
    ) : Shown

    data class YesNo(
        val yes: Boolean,
    ) : Shown

    data class Image(
        val path: String,
    ) : Shown

    data object Empty : Shown
}

/**
 * Turns a stored value into what a person reads. Dispatches on the Engine's `fieldtype` only; field names never
 * appear here. A null value (the Engine's JSON null) or a blank string is [Shown.Empty]. Values the parser does not
 * recognise show as their text, so nothing crashes.
 */
object FieldDisplay {
    private val layoutTypes = setOf("Section Break", "Column Break", "Heading", "Tab Break", "Table")

    fun display(
        field: FieldSchema,
        value: Any?,
        currency: Currency,
        locale: Locale,
    ): Shown {
        val fieldtype = field.fieldtype
        if (value == null || (value is String && value.isBlank())) return Shown.Empty
        if (fieldtype in layoutTypes) return Shown.Empty
        return when (fieldtype) {
            "Currency" -> Shown.Text(money(value, currency))
            "Float", "Int", "Percent" -> Shown.Text(grouped(value, locale))
            "Date" -> Shown.Text(date(value.toString(), locale))
            "Datetime" -> Shown.Text(dateTime(value.toString(), locale))
            "Check" -> Shown.YesNo(isChecked(value))
            "Attach Image" -> Shown.Image(value.toString())
            else -> Shown.Text(value.toString())
        }
    }

    /** The Engine sends amounts in major units; [Money] works in minor units of the currency. */
    private fun money(
        value: Any,
        currency: Currency,
    ): String {
        val major = value.toString().toBigDecimalOrNull() ?: return value.toString()
        val minor = major.movePointRight(currency.decimals).setScale(0, RoundingMode.HALF_UP).toLong()
        return Money(minor).format(currency)
    }

    private fun grouped(
        value: Any,
        locale: Locale,
    ): String {
        val number = value.toString().toBigDecimalOrNull() ?: return value.toString()
        val stripped = number.stripTrailingZeros()
        val format = NumberFormat.getNumberInstance(locale)
        format.maximumFractionDigits = maxOf(0, stripped.scale())
        return format.format(stripped)
    }

    private fun date(
        raw: String,
        locale: Locale,
    ): String {
        val parsed =
            try {
                LocalDate.parse(raw.take(DATE_LENGTH))
            } catch (_: DateTimeParseException) {
                return raw
            }
        return parsed.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    }

    /** Offset times (for example "...Z") are shown in the device's zone; plain times are shown as stored. */
    private fun dateTime(
        raw: String,
        locale: Locale,
    ): String {
        val local =
            try {
                OffsetDateTime
                    .parse(raw)
                    .atZoneSameInstant(ZoneId.systemDefault())
                    .toLocalDateTime()
            } catch (_: DateTimeParseException) {
                try {
                    LocalDateTime.parse(raw.replace(' ', 'T'))
                } catch (_: DateTimeParseException) {
                    return raw
                }
            }
        val format =
            DateTimeFormatter
                .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(locale)
        return local.format(format)
    }

    private fun isChecked(value: Any): Boolean {
        if (value is Boolean) return value
        val text = value.toString().trim()
        return text.equals("true", ignoreCase = true) || (text.toBigDecimalOrNull()?.signum() ?: 0) != 0
    }

    private const val DATE_LENGTH = 10
}
