package com.kora.mobile.feature.records.form

import com.kora.mobile.data.records.LinkOption
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.records.UserDirectory
import com.kora.mobile.data.records.valueOrNull
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.model.Scope

/** The chosen record of a Link or User field: the words to show for it, and its stored values by fieldname. */
data class LinkedRecord(
    val label: String,
    val values: Map<String, Any?> = emptyMap(),
)

/** Where a link field looks up the records it can point at. Fits a fake in tests. */
interface LinkSource {
    /** Records of the field's target that match [term]; every record when it is blank. */
    suspend fun search(
        field: FieldSchema,
        term: String,
    ): RecordResult<List<LinkOption>>

    /** The record stored as [name], or null when it cannot be read (offline, not allowed, gone). */
    suspend fun fetch(
        field: FieldSchema,
        name: String,
    ): LinkedRecord?
}

/** [LinkSource] over the record repository for a Link field and the user directory for a User field. */
class RepositoryLinkSource(
    private val repository: RecordRepository,
    private val users: UserDirectory,
    private val scope: Scope,
) : LinkSource {
    override suspend fun search(
        field: FieldSchema,
        term: String,
    ): RecordResult<List<LinkOption>> =
        if (field.fieldtype == "User") {
            users.search(scope, term)
        } else {
            repository.searchLinks(scope, field.options.orEmpty(), term)
        }

    override suspend fun fetch(
        field: FieldSchema,
        name: String,
    ): LinkedRecord? =
        if (field.fieldtype == "User") {
            (users.find(scope, name) as? RecordResult.Ok)?.value?.let { LinkedRecord(it.label) }
        } else {
            fetchRecord(field.options.orEmpty(), name)
        }

    private suspend fun fetchRecord(
        target: String,
        name: String,
    ): LinkedRecord? {
        val row = (repository.get(scope, target, name) as? RecordResult.Ok)?.value ?: return null
        val titleField = (repository.schema(scope, target) as? RecordResult.Ok)?.value?.titleField.orEmpty()
        val title = row.valueOrNull(titleField)?.toString().orEmpty()
        return LinkedRecord(title.ifBlank { name }, FieldValues.fromJson(row))
    }
}
