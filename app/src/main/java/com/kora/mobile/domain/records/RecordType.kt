package com.kora.mobile.domain.records

import com.kora.mobile.domain.model.FieldSchema

/** What the signed-in user may do with a record type, from the schema's `permissions` block. */
data class Permissions(
    val create: Boolean = false,
    val write: Boolean = false,
    val delete: Boolean = false,
)

/** Who serves the records: the generic resource API, or a module's published operations (Studio's rule). */
sealed interface RecordAccess {
    data object Generic : RecordAccess

    data class OwnerControlled(
        val ownerModuleId: String,
    ) : RecordAccess
}

/** A record type as the Engine describes it. Immutable; built by [RecordTypeDecoder]. */
data class RecordType(
    val name: String,
    val resourceName: String,
    val label: String,
    val titleField: String,
    val searchFields: List<String>,
    val sortField: String,
    val sortOrder: String,
    val isChildTable: Boolean,
    val isSubmittable: Boolean,
    val fields: List<FieldSchema>,
    val permissions: Permissions,
    val access: RecordAccess,
)
