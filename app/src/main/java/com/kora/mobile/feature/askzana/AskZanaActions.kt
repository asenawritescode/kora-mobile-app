package com.kora.mobile.feature.askzana

/** What the sheet's controls do. */
class AskZanaActions(
    val onDraft: (String) -> Unit,
    val onSend: () -> Unit,
    val onApprove: (String) -> Unit,
    val onCancel: (String) -> Unit,
    val onRetry: () -> Unit,
    val onClose: () -> Unit,
)
