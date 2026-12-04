package com.kora.mobile.feature.today

import com.kora.mobile.data.AttentionItem

/** What a tap on the Today page does. The route fills these in. */
data class TodayActions(
    val onOpenPage: (QuickAction) -> Unit,
    val onOpenRequest: (AttentionItem) -> Unit,
    val onOpenApp: (AppEntry) -> Unit,
    val onRetryAttention: () -> Unit,
    val onRetryPages: () -> Unit,
    val onRefresh: () -> Unit,
)
