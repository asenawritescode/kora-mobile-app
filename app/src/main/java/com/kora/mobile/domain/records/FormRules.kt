package com.kora.mobile.domain.records

import com.kora.mobile.domain.model.FieldSchema
import java.time.ZonedDateTime

/**
 * What a record form shows, requires and allows, decided only from the record type's field list and the values typed
 * so far. It dispatches on `fieldtype` and the field's own flags, never on a record or field name.
 */
object FormRules {
    private val layoutTypes = setOf("Section Break", "Column Break", "Heading", "Tab Break", "HTML", "Button")

    /** The field types the phone form can edit; anything else is read-only text or skipped. */
    val supportedTypes =
        setOf(
            "Data",
            "Int",
            "Float",
            "Currency",
            "Percent",
            "Select",
            "Link",
            "User",
            "Date",
            "Datetime",
            "Check",
            "Text",
            "Table",
            "Attach Image",
        )

    fun isLayout(field: FieldSchema): Boolean = field.fieldtype in layoutTypes

    /** Values a blank form starts with: the field's default, dates at [now], a required choice at its first option. */
    fun initialValues(
        fields: List<FieldSchema>,
        now: ZonedDateTime,
    ): Map<String, Any?> =
        buildMap {
            for (field in fields) {
                if (isLayout(field)) continue
                FormDefaults.of(field, now)?.let { put(field.fieldname, it) }
            }
        }

    /** Shown unless hidden or its `depends_on` is false; an expression that cannot be read counts as shown. */
    fun visible(
        field: FieldSchema,
        values: Map<String, Any?>,
    ): Boolean = !field.hidden && (FormExpression.evaluate(field.dependsOn, values) ?: true)

    /** `reqd`, or its `mandatory_depends_on` holds; an expression that cannot be read counts as not required. */
    fun required(
        field: FieldSchema,
        values: Map<String, Any?>,
    ): Boolean = field.reqd || (FormExpression.evaluate(field.mandatoryDependsOn, values) ?: false)

    /** The person can type in it: not layout, not computed, and not read-only (except on create when allowed). */
    fun editable(
        field: FieldSchema,
        isNew: Boolean,
    ): Boolean =
        !isLayout(field) &&
            field.computed.isNullOrBlank() &&
            (!field.readOnly || (isNew && field.editableOnCreate))

    fun supported(field: FieldSchema): Boolean = field.fieldtype in supportedTypes || isLayout(field)

    /** Required, fillable fields of an unknown type: the form cannot be finished on the phone. */
    fun unsupportedRequired(fields: List<FieldSchema>): List<FieldSchema> =
        fields.filter { !supported(it) && it.reqd && !it.hidden && editable(it, isNew = true) }

    /** The form can be completed here: every required field has an editor. */
    fun supported(fields: List<FieldSchema>): Boolean = unsupportedRequired(fields).isEmpty()
}
