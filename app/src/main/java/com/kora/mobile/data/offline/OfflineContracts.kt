package com.kora.mobile.data.offline

data class SyncResult(val acknowledged: Int, val error: Exception?, val retryAt: Long? = null)

/** What a saved write shows in lists: a sale's number, its total in minor units and the currency code. */
data class IntentDisplay(
    val number: String,
    val totalMinor: Long,
    val currencyCode: String,
)
