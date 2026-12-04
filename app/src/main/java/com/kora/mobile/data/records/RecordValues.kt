package com.kora.mobile.data.records

import org.json.JSONObject

/** A row's value as Kotlin reads it: the Engine's JSON null, and a missing key, are both null. */
fun JSONObject.valueOrNull(name: String): Any? = if (isNull(name)) null else opt(name)
