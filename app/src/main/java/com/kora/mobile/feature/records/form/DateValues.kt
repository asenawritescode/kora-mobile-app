package com.kora.mobile.feature.records.form

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/** How a form holds a date (`yyyy-MM-dd`) and a date with a time (an ISO instant), and how it reads them back. */
internal object DateValues {
    private const val DATE_LENGTH = 10

    /** The day of a stored date, or null when there is none or it is not a date. */
    fun date(value: Any?): LocalDate? {
        val text = value?.toString()?.trim().orEmpty()
        if (text.length < DATE_LENGTH) return null
        return try {
            LocalDate.parse(text.take(DATE_LENGTH))
        } catch (_: DateTimeParseException) {
            null
        }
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
    fun stored(
        local: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val minute = ZonedDateTime.of(local, zone).truncatedTo(ChronoUnit.MINUTES)
        return minute.toInstant().toString()
    }

    fun atTime(
        date: LocalDate,
        time: LocalTime?,
    ): LocalDateTime = date.atTime(time ?: LocalTime.MIDNIGHT)
}
