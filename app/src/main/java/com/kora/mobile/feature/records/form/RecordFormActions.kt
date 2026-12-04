package com.kora.mobile.feature.records.form

/** What the form page can ask for. */
class RecordFormActions(
    val onChange: (String, Any?) -> Unit,
    val onSave: () -> Unit,
    val onReload: () -> Unit,
    val onRetry: () -> Unit,
    val onClose: () -> Unit,
)
