package com.kora.mobile.frame

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class NotificationsPageScreenshotTest {
    @Test
    fun recordsNotificationsList() {
        captureLightAndDark("notifications__list") {
            Column(modifier = Modifier.fillMaxSize()) {
                NotificationsPage(
                    rows = sampleRows,
                    filter = NotificationFilter.All,
                    onFilterChange = {},
                    onOpen = {},
                    onMarkAllRead = {},
                    onOpenSettings = {},
                )
            }
        }
    }

    @Test
    fun recordsNotificationsEmpty() {
        captureLightAndDark("notifications__empty") {
            Column(modifier = Modifier.fillMaxSize()) {
                NotificationsPage(
                    rows = sampleRows.map { it.copy(unread = false) },
                    filter = NotificationFilter.Unread,
                    onFilterChange = {},
                    onOpen = {},
                    onMarkAllRead = {},
                    onOpenSettings = {},
                )
            }
        }
    }
}

private val sampleRows =
    listOf(
        NotificationRow(
            id = "1",
            kind = NotificationRowKind.Mention,
            title = "Mercy mentioned you on S-0426",
            detail = "“@Amina can you confirm the discount?”",
            time = "5 min ago",
            unread = true,
        ),
        NotificationRow(
            id = "2",
            kind = NotificationRowKind.Flag,
            title = "Discount of 15% waits for you",
            detail = "DSC-0007 by Joseph Kariuki",
            time = "20 min ago",
            unread = true,
        ),
        NotificationRow(
            id = "3",
            kind = NotificationRowKind.Stock,
            title = "Sugar 1 kg is low: 6 left",
            detail = "Reorder level is 20",
            time = "1 hour ago",
            unread = true,
        ),
        NotificationRow(
            id = "4",
            kind = NotificationRowKind.Summary,
            title = "Weekly summary is ready",
            detail = "Sales up 12% on last week",
            time = "Yesterday",
            unread = false,
        ),
        NotificationRow(
            id = "5",
            kind = NotificationRowKind.Done,
            title = "Peter’s refund was approved",
            detail = "By Amina Wanjiru",
            time = "2 days ago",
            unread = false,
        ),
    )
