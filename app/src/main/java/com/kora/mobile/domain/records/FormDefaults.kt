package com.kora.mobile.domain.records

import com.kora.mobile.domain.model.FieldSchema
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** The value a field starts with on a blank form, from its configured default or from its type. */
internal object FormDefaults {
    private val numberTypes = setOf("Float", "Currency", "Percent")
    private val todayWords = setOf("today", "__today__")

    fun of(
        field: FieldSchema,
        now: ZonedDateTime,
    ): Any? {
        val default = field.defaultValue.orEmpty()
        return if (default.isEmpty()) blankDefault(field, now) else configuredDefault(field, default, now)
    }

    private fun blankDefault(
        field: FieldSchema,
        now: ZonedDateTime,
    ): Any? =
        when {
            field.fieldtype == "Date" -> dateOf(now)
            field.fieldtype == "Datetime" -> instantOf(now)
            field.reqd && (field.fieldtype == "Select" || field.fieldtype == "Data") ->
                firstOption(field.options.orEmpty())
            else -> null
        }

    private fun configuredDefault(
        field: FieldSchema,
        default: String,
        now: ZonedDateTime,
    ): Any? =
        when {
            default in todayWords -> dateOf(now)
            field.fieldtype == "Datetime" && default.equals("now", ignoreCase = true) -> instantOf(now)
            field.fieldtype == "Check" -> default == "1" || default.equals("true", ignoreCase = true)
            field.fieldtype == "Int" -> default.toLongOrNull()
            field.fieldtype in numberTypes -> default.toDoubleOrNull() ?: default
            else -> default
        }

    /** A required choice has no empty state: it starts on its first option. Only a multi-line list is a choice. */
    private fun firstOption(options: String): String? =
        options
            .takeIf { '\n' in it }
            ?.lines()
            ?.map { it.trim() }
            ?.firstOrNull { it.isNotEmpty() }

    private fun dateOf(now: ZonedDateTime): String = now.toLocalDate().toString()

    private fun instantOf(now: ZonedDateTime): String = now.truncatedTo(ChronoUnit.MINUTES).toInstant().toString()
}
