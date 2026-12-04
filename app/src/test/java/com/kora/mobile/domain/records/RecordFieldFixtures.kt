package com.kora.mobile.domain.records

import com.kora.mobile.domain.model.FieldConstraint
import com.kora.mobile.domain.model.FieldSchema
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** Reads the captured Engine record type answers in `resources/records/` into [FieldSchema]s for rule tests. */
internal object RecordFieldFixtures {
    fun fields(path: String): List<FieldSchema> {
        val text = checkNotNull(javaClass.getResource("/records/$path")) { "missing records/$path" }.readText()
        val doctype =
            Json
                .parseToJsonElement(text)
                .jsonObject
                .getValue("data")
                .jsonObject
                .getValue("doctype")
        return doctype.jsonObject
            .getValue("fields")
            .jsonArray
            .map { field(it.jsonObject) }
    }

    private fun field(json: JsonObject): FieldSchema =
        FieldSchema(
            fieldname = text(json, "fieldname").orEmpty(),
            label = text(json, "label").orEmpty(),
            fieldtype = text(json, "fieldtype").orEmpty(),
            options = text(json, "options"),
            reqd = flag(json, "reqd"),
            readOnly = flag(json, "read_only"),
            editableOnCreate = flag(json, "editable_on_create"),
            hidden = flag(json, "hidden"),
            defaultValue = text(json, "default"),
            dependsOn = text(json, "depends_on"),
            mandatoryDependsOn = text(json, "mandatory_depends_on"),
            constraints = (json["constraints"] as? JsonArray).orEmpty().map { constraint(it.jsonObject) },
            computed = text(json, "computed"),
        )

    private fun constraint(json: JsonObject): FieldConstraint =
        FieldConstraint(
            type = text(json, "type").orEmpty(),
            value = text(json, "value"),
            pattern = text(json, "pattern"),
            message = text(json, "message").orEmpty(),
            condition = text(json, "condition"),
        )

    private fun text(
        json: JsonObject,
        key: String,
    ): String? = (json[key] as? JsonPrimitive)?.contentOrNull

    private fun flag(
        json: JsonObject,
        key: String,
    ): Boolean = (json[key] as? JsonPrimitive)?.booleanOrNull ?: false
}
