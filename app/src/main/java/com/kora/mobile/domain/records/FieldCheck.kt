package com.kora.mobile.domain.records

import com.kora.mobile.domain.model.FieldConstraint
import com.kora.mobile.domain.model.FieldSchema

/** Why a field value is refused. The words shown for each kind belong to the screen. */
enum class FieldProblemKind { Required, TooSmall, TooLarge, TooShort, TooLong, WrongFormat, NotAllowed, Refused }

/** A refused field: the [kind], plus the constraint's own [message] when a constraint caused it (else empty). */
data class FieldProblem(
    val kind: FieldProblemKind,
    val message: String = "",
)

/** Checks typed values against the record type's required flags and constraints, before anything is sent. */
object FieldCheck {
    /**
     * The problems by fieldname; an empty map means the form can be sent. Hidden, layout, computed and read-only
     * fields are skipped: the person cannot fix them, and the Engine fills them.
     */
    fun check(
        fields: List<FieldSchema>,
        values: Map<String, Any?>,
    ): Map<String, FieldProblem> =
        buildMap {
            for (field in fields) {
                checkField(field, values)?.let { put(field.fieldname, it) }
            }
        }

    private fun checkField(
        field: FieldSchema,
        values: Map<String, Any?>,
    ): FieldProblem? {
        if (!FormRules.visible(field, values) || !FormRules.editable(field, isNew = true)) return null
        val value = values[field.fieldname]
        return when {
            isEmpty(value) -> FieldProblem(FieldProblemKind.Required).takeIf { FormRules.required(field, values) }
            else -> field.constraints.firstNotNullOfOrNull { violation(it, value, values) }
        }
    }

    private fun isEmpty(value: Any?): Boolean =
        value == null || value == "" || (value is Collection<*> && value.isEmpty())

    private fun violation(
        constraint: FieldConstraint,
        value: Any?,
        values: Map<String, Any?>,
    ): FieldProblem? {
        val applies = constraint.condition?.takeIf { it.isNotBlank() }?.let { FormExpression.evaluateToken(it, values) }
        if (applies == false) return null
        val kind = kindBroken(constraint, value) ?: return null
        return FieldProblem(kind, constraint.message)
    }

    private fun kindBroken(
        constraint: FieldConstraint,
        value: Any?,
    ): FieldProblemKind? {
        val text = value.toString()
        val number = FormExpression.toNumber(value)
        val limit = constraint.value?.toDoubleOrNull()
        return when (constraint.type.lowercase()) {
            "min" -> FieldProblemKind.TooSmall.takeIf { limit != null && number < limit }
            "max" -> FieldProblemKind.TooLarge.takeIf { limit != null && number > limit }
            "min_length" -> FieldProblemKind.TooShort.takeIf { limit != null && text.length < limit }
            "max_length" -> FieldProblemKind.TooLong.takeIf { limit != null && text.length > limit }
            "regex", "pattern" -> FieldProblemKind.WrongFormat.takeIf { !matches(constraint, text) }
            "one_of" -> FieldProblemKind.NotAllowed.takeIf { text !in options(constraint) }
            "not_one_of" -> FieldProblemKind.Refused.takeIf { text in options(constraint) }
            else -> null
        }
    }

    private fun options(constraint: FieldConstraint): List<String> =
        constraint.values.ifEmpty { listOfNotNull(constraint.value) }

    /** True when the text fits the pattern; a missing or invalid pattern accepts everything. */
    private fun matches(
        constraint: FieldConstraint,
        text: String,
    ): Boolean {
        val pattern = constraint.pattern ?: constraint.value
        val regex = pattern?.takeIf { it.isNotEmpty() }?.let { runCatching { Regex(it) }.getOrNull() }
        return regex?.containsMatchIn(text) ?: true
    }
}
