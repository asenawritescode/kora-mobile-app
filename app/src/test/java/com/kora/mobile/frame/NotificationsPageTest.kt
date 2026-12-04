package com.kora.mobile.frame

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class NotificationsPageTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun matchingKeepsTheRowsOfTheChosenTab() {
        val cases =
            listOf(
                Triple(NotificationFilter.All, listOf("1", "2", "3"), listOf("1", "2", "3")),
                Triple(NotificationFilter.Unread, listOf("1", "2", "3"), listOf("1", "2")),
                Triple(NotificationFilter.Mentions, listOf("1", "2", "3"), listOf("1")),
                Triple(NotificationFilter.Mentions, listOf("2"), emptyList()),
                Triple(NotificationFilter.Unread, emptyList(), emptyList()),
            )
        cases.forEach { (filter, ids, expected) ->
            val rows = ids.map { row(id = it, unread = it != "3", mention = it == "1") }
            val kept = rows.matching(filter).map { it.id }
            assertEquals("tab $filter over $ids", expected, kept)
        }
    }

    @Test
    fun tappingARowReportsItsId() {
        var opened: String? = null
        rule.setContent {
            ZanaTheme(dark = false) {
                NotificationsPage(
                    rows = listOf(row(id = "42", unread = true, mention = false)),
                    filter = NotificationFilter.All,
                    onFilterChange = {},
                    onOpen = { opened = it },
                    onMarkAllRead = {},
                    onOpenSettings = {},
                )
            }
        }
        rule.onNodeWithText("Row 42").performClick()
        assertEquals("42", opened)
    }

    private fun row(
        id: String,
        unread: Boolean,
        mention: Boolean,
    ) = NotificationRow(
        id = id,
        kind = if (mention) NotificationRowKind.Mention else NotificationRowKind.Other,
        title = "Row $id",
        detail = "detail",
        time = "now",
        unread = unread,
    )
}
