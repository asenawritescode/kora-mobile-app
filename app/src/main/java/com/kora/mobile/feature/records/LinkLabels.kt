package com.kora.mobile.feature.records

import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.records.valueOrNull
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** What reading one linked record found: its title, and whether the person is refused the type or the record. */
internal data class LinkRead(
    val label: String?,
    val refused: Boolean,
)

/**
 * Reads the title of linked records for [scope]: the target type's title field, one read per (target, value) pair.
 * Shared by the record page and the record list, so a Link shows the same title in both.
 */
internal class LinkLabels(
    private val scope: Scope,
    private val repository: RecordRepository,
) {
    /** The label of a linked record, and whether the person is refused the type or the record. */
    suspend fun read(
        target: String,
        value: String,
    ): LinkRead {
        val found = repository.schema(scope, target)
        val schema = (found as? RecordResult.Ok)?.value ?: return LinkRead(null, found is RecordResult.Refused)
        val resource = schema.resourceName.ifBlank { target }
        val linked = repository.get(scope, resource, value)
        val record = (linked as? RecordResult.Ok)?.value
        val label = record?.valueOrNull(schema.titleField)?.toString()?.takeIf(String::isNotBlank)
        return LinkRead(label, linked is RecordResult.Refused)
    }

    /** One read per pair in [wanted], in parallel. */
    suspend fun readAll(wanted: Set<Pair<String, String>>): Map<Pair<String, String>, LinkRead> =
        coroutineScope { wanted.map { key -> async { key to read(key.first, key.second) } }.awaitAll().toMap() }
}
