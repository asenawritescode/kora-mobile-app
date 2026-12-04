package com.kora.mobile.design.components

/** The words of a date field and its dialogs. The caller supplies them; the design layer reads no resources. */
data class ZanaDateTexts(
    val datePickTitle: String,
    val timePickTitle: String,
    val confirm: String,
    val cancel: String,
    val clear: String,
)
