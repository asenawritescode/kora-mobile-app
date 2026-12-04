@file:Suppress("MatchingDeclarationName")

package com.kora.mobile.frame

import android.text.format.DateUtils
import com.kora.mobile.data.NotificationItem
import com.kora.mobile.domain.NavigationModel
import com.kora.mobile.domain.NotificationKind

/** The words the feed uses when the Engine sent none, and how a time reads ("5 min ago"). */
class NotificationWording(
    val fallbackTitle: String,
    val fallbackDetail: String,
    val timeAgo: (occurredAt: Long) -> String,
)

/**
 * The list row of a feed entry. Wording follows Studio: the Engine's title, else the record's name, else
 * [NotificationWording.fallbackTitle]; the Engine's message, else the readable record type, else
 * [NotificationWording.fallbackDetail]. Event types and ids never reach the screen.
 */
internal fun NotificationItem.toRow(wording: NotificationWording): NotificationRow =
    NotificationRow(
        id = id,
        kind = kind.toRowKind(),
        title = title ?: docName ?: wording.fallbackTitle,
        detail = message ?: doctype?.let(NavigationModel::humanize) ?: wording.fallbackDetail,
        time = wording.timeAgo(occurredAt),
        unread = !read,
    )

internal fun NotificationKind.toRowKind(): NotificationRowKind =
    when (this) {
        NotificationKind.Mention -> NotificationRowKind.Mention
        NotificationKind.Done -> NotificationRowKind.Done
        NotificationKind.Flag -> NotificationRowKind.Flag
        NotificationKind.Stock -> NotificationRowKind.Stock
        NotificationKind.Summary -> NotificationRowKind.Summary
        NotificationKind.Other -> NotificationRowKind.Other
    }

/** A time worded relative to [now], in the phone's language: "5 minutes ago", "Yesterday". */
internal fun relativeTime(
    occurredAt: Long,
    now: Long,
): String = DateUtils.getRelativeTimeSpanString(occurredAt, now, DateUtils.MINUTE_IN_MILLIS).toString()
