package com.kora.mobile.feature.records

import com.kora.mobile.domain.Currency

/** How a record screen reads the workspace currency; it is asked once per view model. */
fun interface CurrencySupplier {
    suspend fun currency(): Currency
}
