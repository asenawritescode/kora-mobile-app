package com.kora.mobile.data

import com.kora.mobile.domain.NotificationKind
import org.json.JSONObject
import java.time.OffsetDateTime

/**
 * One entry of the feed. [title] and [message] are what the Engine sent, if anything; when they are null the screen
 * words the entry from [doctype], [docName] and [operation], the way Studio does.
 */
data class NotificationItem(
    val id: String,
    val type: String,
    val title: String?,
    val message: String?,
    val doctype: String?,
    val docName: String?,
    val operation: String?,
    val occurredAt: Long,
    val read: Boolean = false,
) {
    val kind: NotificationKind get() = NotificationKind.of(type)

    fun toJson(): String =
        JSONObject()
            .put("id", id)
            .put("type", type)
            .put("title", title)
            .put("message", message)
            .put("doctype", doctype)
            .put("doc_name", docName)
            .put("operation", operation)
            .put("occurred_at", occurredAt)
            .put("read", read)
            .toString()

    companion object {
        /** An item saved with [toJson], or null when the text is damaged. */
        fun fromJson(text: String): NotificationItem? =
            runCatching {
                val json = JSONObject(text)
                NotificationItem(
                    id = json.getString("id"),
                    type = json.getString("type"),
                    title = json.optText("title"),
                    message = json.optText("message"),
                    doctype = json.optText("doctype"),
                    docName = json.optText("doc_name"),
                    operation = json.optText("operation"),
                    occurredAt = json.getLong("occurred_at"),
                    read = json.optBoolean("read"),
                )
            }.getOrNull()

        /**
         * The entry for one realtime event, or null when the event is not a notification. As in Studio: a `change`
         * or `notification` event is one, except an inbox event for a request (it belongs to approvals). An event
         * without an id gets one from its text so a replay does not add it twice.
         */
        fun fromEvent(
            raw: String,
            now: Long,
        ): NotificationItem? {
            val json = runCatching { JSONObject(raw) }.getOrNull()
            val type = json?.optString("type").orEmpty()
            val payload = json?.optJSONObject("payload")
            val isInbox = type == "change" && json?.optText("operation") == "notification"
            val isRequest = isInbox && payload?.opt("request_id") is String
            val isFeedType = type == "change" || type == "notification"
            if (json == null || !isFeedType || isRequest) return null
            val named = isInbox || type == "notification"
            return NotificationItem(
                id = json.optText("id") ?: "raw-${raw.hashCode()}",
                type = type,
                title = if (named) (payload?.optText("title") ?: json.optText("title")) else null,
                message = if (named) (payload?.optText("message") ?: json.optText("message")) else null,
                doctype = json.optText("doctype"),
                docName = json.optText("doc_name"),
                operation = json.optText("operation"),
                occurredAt = json.optText("occurred_at")?.let(::parseTime) ?: now,
            )
        }

        private fun parseTime(value: String): Long? =
            runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()

        private fun JSONObject.optText(key: String): String? =
            if (isNull(key)) {
                null
            } else {
                optString(key).ifEmpty { null }
            }
    }
}
