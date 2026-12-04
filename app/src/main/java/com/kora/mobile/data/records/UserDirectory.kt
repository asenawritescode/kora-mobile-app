package com.kora.mobile.data.records

import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.CancellationException
import org.json.JSONArray

/**
 * The workspace's people, for a User field: the Engine's user directory (not a record list). Rows become
 * [LinkOption]s whose name is what the field stores and whose label is the person's full name, else their email.
 */
class UserDirectory(
    private val transport: RecordTransport,
) {
    /** People matching [term] (all, first page, when blank). */
    suspend fun search(
        scope: Scope,
        term: String,
    ): RecordResult<List<LinkOption>> {
        val query =
            buildMap {
                put("limit", LIMIT.toString())
                if (term.isNotBlank()) put("q", term.trim())
            }
        return read(scope, query)
    }

    /** The person stored as [name], or null when the directory does not know them. */
    suspend fun find(
        scope: Scope,
        name: String,
    ): RecordResult<LinkOption?> =
        when (val found = read(scope, mapOf("names" to name))) {
            is RecordResult.Ok -> RecordResult.Ok(found.value.firstOrNull { it.name == name })
            else -> found.withoutValue()
        }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun read(
        scope: Scope,
        query: Map<String, String>,
    ): RecordResult<List<LinkOption>> =
        try {
            val rows = transport.get(scope, PATH, query).data as? JSONArray
            RecordResult.Ok(
                (0 until (rows?.length() ?: 0)).mapNotNull { rows?.optJSONObject(it) }.map { row ->
                    val name = row.optString("name")
                    val label = row.optString("full_name").ifBlank { row.optString("email") }
                    LinkOption(name, label.ifBlank { name })
                },
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: KoraError) {
            if (error.code == "network_error" || (error.retryable && error.status == null)) {
                RecordResult.Offline
            } else {
                RecordResult.Failed(error)
            }
        }

    private fun RecordResult<*>.withoutValue(): RecordResult<Nothing> =
        when (this) {
            is RecordResult.Ok -> error("an Ok result has a value")
            is RecordResult.Offline -> this
            is RecordResult.Refused -> this
            is RecordResult.NotFound -> this
            is RecordResult.Invalid -> this
            is RecordResult.Conflict -> this
            is RecordResult.Failed -> this
        }

    private companion object {
        const val PATH = "/api/v1/system/user-directory"
        const val LIMIT = 25
    }
}
