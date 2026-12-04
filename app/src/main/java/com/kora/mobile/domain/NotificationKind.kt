package com.kora.mobile.domain

/** What a notification is about; decides its icon and tint. Same classes and rules as Studio. */
enum class NotificationKind {
    Mention,
    Done,
    Flag,
    Stock,
    Summary,
    Other,
    ;

    companion object {
        /** Ordered rules over the event type; the first match wins. Done is before Flag so "approved" reads as done. */
        private val rules: List<Pair<Regex, NotificationKind>> =
            listOf(
                Regex("mention", RegexOption.IGNORE_CASE) to Mention,
                Regex("approved|done|complete|success", RegexOption.IGNORE_CASE) to Done,
                Regex("approv|request|review|waits?", RegexOption.IGNORE_CASE) to Flag,
                Regex("stock|inventory|reorder", RegexOption.IGNORE_CASE) to Stock,
                Regex("summary|report|digest", RegexOption.IGNORE_CASE) to Summary,
            )

        /** The kind for an event [type]; [Other] when no rule matches. */
        fun of(type: String): NotificationKind =
            rules.firstOrNull { (pattern, _) -> pattern.containsMatchIn(type) }?.second ?: Other
    }
}
