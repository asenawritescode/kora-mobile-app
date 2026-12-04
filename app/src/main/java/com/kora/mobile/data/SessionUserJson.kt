package com.kora.mobile.data

import org.json.JSONObject

/** The person the Engine's hand-off answered with, or null when the answer names nobody. */
internal fun sessionUserOf(json: JSONObject): SessionUser? {
    val name = json.optString("name").takeIf(String::isNotBlank) ?: return null
    val roles =
        json.optJSONArray("roles")?.let { array -> (0 until array.length()).map { array.optString(it) } }.orEmpty()
    return SessionUser(name, json.optString("email"), json.optString("full_name"), roles)
}
