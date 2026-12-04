package com.kora.mobile.data.records

import org.json.JSONArray

/** One page request for a record list. [fields] null asks for the Engine's default columns. */
data class RecordQuery(
    val search: String = "",
    val orderBy: String = "",
    val limit: Int = PAGE_SIZE,
    val offset: Int = 0,
    val fields: List<String>? = null,
) {
    /** The query string the Engine's resource list takes; blank options are left out. */
    fun toParams(): Map<String, String> =
        buildMap {
            put("limit", limit.toString())
            put("offset", offset.toString())
            if (orderBy.isNotBlank()) put("order_by", orderBy)
            if (search.isNotBlank()) put("search", search.trim())
            fields?.let { put("fields", JSONArray(it).toString()) }
        }

    /** The request for the page after this one. */
    fun next(): RecordQuery = copy(offset = offset + limit)

    companion object {
        const val PAGE_SIZE = 50
    }
}

/**
 * One page of rows. [total] is the Engine's `meta.total` (zero when the answer has none, as for an empty list), or
 * null when the transport could not read it; then [hasMore] falls back to "the page came back full".
 */
data class RecordPage(
    val rows: List<org.json.JSONObject>,
    val total: Int?,
    val hasMore: Boolean,
)

/** One choice in a link picker: the stored [name] and the [label] shown to the person. */
data class LinkOption(
    val name: String,
    val label: String,
)
