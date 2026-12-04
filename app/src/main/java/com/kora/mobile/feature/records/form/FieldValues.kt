package com.kora.mobile.feature.records.form

import com.kora.mobile.domain.model.FieldSchema
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * How a form holds the value of one field while it is typed: text for every kind of text and number (the check and
 * the send step turn it into a number), a boolean for a check, `yyyy-MM-dd` for a date, an ISO instant for a date
 * and time, and a list of row maps for a child table. Dispatches on `fieldtype`, never on a name.
 */
internal object FieldValues {
    private val numberTypes = setOf("Int", "Float", "Currency", "Percent")

    /** The choices of a Select, or of a Data field that lists them, one per line; blank lines are dropped. */
    fun choices(field: FieldSchema): List<String> =
        field.options
            .orEmpty()
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    /** A Select, or a Data field whose options are a list, is a choice among [choices]. */
    fun isChoice(field: FieldSchema): Boolean =
        field.fieldtype == "Select" || (field.fieldtype == "Data" && '\n' in field.options.orEmpty())

    /** The text a typed field shows for a stored value: a number without a trailing ".0", blank for no value. */
    fun text(
        field: FieldSchema,
        value: Any?,
    ): String =
        when {
            value == null || value == JSONObject.NULL -> ""
            field.fieldtype in numberTypes -> numberText(value)
            else -> value.toString()
        }

    private fun numberText(value: Any): String {
        val number = value.toString().toBigDecimalOrNull() ?: return value.toString()
        return if (number.signum() == 0) "0" else stripped(number)
    }

    private fun stripped(number: BigDecimal): String = number.stripTrailingZeros().toPlainString()

    /** What typing [raw] into a number field keeps: digits, one "." (not for an Int) and a leading "-". */
    fun typedNumber(
        field: FieldSchema,
        raw: String,
    ): String {
        val whole = field.fieldtype == "Int"
        val negative = raw.trimStart().startsWith("-")
        val body = StringBuilder()
        var point = false
        for (ch in raw) {
            when {
                ch in '0'..'9' -> body.append(ch)
                ch == '.' && !whole && !point -> {
                    point = true
                    body.append(ch)
                }
            }
        }
        return (if (negative) "-" else "") + body
    }

    fun checked(value: Any?): Boolean =
        when (value) {
            is Boolean -> value
            null -> false
            else -> value.toString().let { it == "1" || it.equals("true", ignoreCase = true) }
        }

    fun date(value: Any?): LocalDate? =
        try {
            value?.toString()?.takeIf { it.length >= DATE_LENGTH }?.take(DATE_LENGTH)?.let(LocalDate::parse)
        } catch (_: DateTimeParseException) {
            null
        }

    /** A stored date and time as the device's local date and time; plain text without an offset is taken as local. */
    fun dateTime(
        value: Any?,
        zone: ZoneId = ZoneId.systemDefault(),
    ): LocalDateTime? {
        val raw = value?.toString()?.takeIf { it.isNotBlank() } ?: return null
        return try {
            OffsetDateTime.parse(raw).atZoneSameInstant(zone).toLocalDateTime()
        } catch (_: DateTimeParseException) {
            try {
                LocalDateTime.parse(raw.replace(' ', 'T'))
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }

    /** The stored form of a chosen local date and time: an ISO instant to the minute, as a blank form starts with. */
    fun storedDateTime(
        local: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String = ZonedDateTime.of(local, zone).truncatedTo(ChronoUnit.MINUTES).toInstant().toString()

    fun atTime(
        date: LocalDate,
        time: LocalTime?,
    ): LocalDateTime = date.atTime(time ?: LocalTime.MIDNIGHT)

    /** True when nothing is typed: no value, blank text, or an empty list. */
    fun isBlank(value: Any?): Boolean =
        value == null ||
            value == JSONObject.NULL ||
            value.toString().isBlank() ||
            (value is Collection<*> && value.isEmpty())

    /** A record's JSON as form values: JSON null becomes null and child rows become lists of maps. */
    fun fromJson(json: JSONObject): Map<String, Any?> =
        json.keys().asSequence().associateWith { key -> plain(json.opt(key)) }

    private fun plain(value: Any?): Any? =
        when (value) {
            null, JSONObject.NULL -> null
            is JSONObject -> fromJson(value)
            is JSONArray -> (0 until value.length()).map { plain(value.opt(it)) }
            else -> value
        }

    private const val DATE_LENGTH = 10
}
