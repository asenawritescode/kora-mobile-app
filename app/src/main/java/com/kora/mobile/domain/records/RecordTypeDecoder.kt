package com.kora.mobile.domain.records

import com.kora.mobile.domain.model.FieldConstraint
import com.kora.mobile.domain.model.FieldSchema
import org.json.JSONArray
import org.json.JSONObject

/**
 * Decodes the Engine's schema answer (`GET /api/v1/system/doctype/<name>`) into a [RecordType].
 * Missing keys take safe defaults; a missing `permissions` block means nothing is allowed.
 */
object RecordTypeDecoder {
    /** Accepts the whole envelope (`{"data": {"doctype", "permissions"}}`) or its `data` object. */
    fun decode(json: JSONObject): RecordType {
        val data = json.optJSONObject("data") ?: json
        val doctype = data.optJSONObject("doctype") ?: JSONObject()
        val name = doctype.optString("name")
        return RecordType(
            name = name,
            resourceName = doctype.optString("resource_name").ifBlank { name },
            label = name,
            titleField = doctype.optString("title_field").ifBlank { "name" },
            searchFields = splitList(doctype.optString("search_fields")),
            sortField = doctype.optString("sort_field").ifBlank { "modified" },
            sortOrder = doctype.optString("sort_order").ifBlank { "DESC" },
            isChildTable = doctype.optBoolean("is_child_table"),
            isSubmittable = doctype.optBoolean("is_submittable"),
            fields = decodeFields(doctype.optJSONArray("fields")),
            permissions = decodePermissions(data.optJSONObject("permissions")),
            access = decodeAccess(doctype),
        )
    }

    private fun decodePermissions(block: JSONObject?): Permissions =
        Permissions(
            create = block?.optBoolean("create") == true,
            write = block?.optBoolean("write") == true,
            delete = block?.optBoolean("delete") == true,
        )

    /**
     * Same rule as Studio's `recordAccessFor`: no owner means generic; a published module with a mode other than
     * `commands_only` is generic too; any other owned type is owner-controlled.
     */
    private fun decodeAccess(doctype: JSONObject): RecordAccess {
        val owner = doctype.optString("module_owner_id")
        if (owner.isBlank()) return RecordAccess.Generic
        val published = doctype.optString("module_access") == "published"
        val crudMode = doctype.optString("module_ownership_mode") != "commands_only"
        return if (published && crudMode) RecordAccess.Generic else RecordAccess.OwnerControlled(owner)
    }

    private fun decodeFields(rows: JSONArray?): List<FieldSchema> {
        if (rows == null) return emptyList()
        return (0 until rows.length()).mapNotNull { index ->
            rows.optJSONObject(index)?.let { decodeField(it, index) }
        }
    }

    private fun decodeField(
        field: JSONObject,
        index: Int,
    ): FieldSchema {
        val name = field.optString("fieldname").ifBlank { "_layout_$index" }
        return FieldSchema(
            fieldname = name,
            label = field.optString("label").ifBlank { name },
            fieldtype = field.optString("fieldtype").ifBlank { "Data" },
            options = field.optString("options").ifBlank { null },
            reqd = field.optBoolean("reqd"),
            readOnly = field.optBoolean("read_only"),
            editableOnCreate = field.optBoolean("editable_on_create"),
            hidden = field.optBoolean("hidden"),
            defaultValue = field.optString("default").ifBlank { null },
            dependsOn = field.optString("depends_on").ifBlank { null },
            mandatoryDependsOn = field.optString("mandatory_depends_on").ifBlank { null },
            description = field.optString("description").ifBlank { null },
            inListView = field.optBoolean("in_list_view"),
            linkedField = field.optString("linked_field").ifBlank { null },
            bold = field.optBoolean("bold"),
            accept = field.optString("accept").ifBlank { null },
            constraints = decodeConstraints(field.optJSONArray("constraints")),
            computed = field.optString("computed").ifBlank { null },
        )
    }

    private fun decodeConstraints(rows: JSONArray?): List<FieldConstraint> {
        if (rows == null) return emptyList()
        return (0 until rows.length()).mapNotNull { index ->
            rows.optJSONObject(index)?.let { item ->
                FieldConstraint(
                    type = item.optString("type"),
                    value = if (item.has("value") && !item.isNull("value")) item.opt("value").toString() else null,
                    values = decodeStrings(item.optJSONArray("values")),
                    pattern = item.optString("pattern").ifBlank { null },
                    message = item.optString("message"),
                    condition = item.optString("condition").ifBlank { null },
                )
            }
        }
    }

    private fun decodeStrings(rows: JSONArray?): List<String> {
        if (rows == null) return emptyList()
        return (0 until rows.length()).map { rows.optString(it) }
    }

    /** `search_fields` is a comma-separated list in the Engine's answer. */
    private fun splitList(raw: String): List<String> = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}
