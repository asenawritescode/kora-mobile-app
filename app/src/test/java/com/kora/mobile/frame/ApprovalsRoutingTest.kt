package com.kora.mobile.frame

import com.kora.mobile.navigation.ApprovalsPage
import com.kora.mobile.navigation.Page
import com.kora.mobile.navigation.Till
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Studio's `/workspace/requests` is a system page, not a record type. The phone opens its approvals page for it when
 * the workspace publishes the request inbox, and never reads it as a record list.
 */
class ApprovalsRoutingTest {
    private val inbox = "/workspace/requests"

    @Test
    fun theInboxRouteOpensApprovalsOnlyWhereTheInboxIsPublished() {
        val cases =
            listOf(
                Triple("shop with the inbox", NavigationFixtures.tillShop, inbox) to ApprovalsPage,
                Triple("trailing slash", NavigationFixtures.tillShop, "$inbox/") to ApprovalsPage,
                Triple("shop without the inbox", NavigationFixtures.noTillShop, inbox) to Page(inbox),
            )
        for ((input, expected) in cases) assertEquals(input.first, expected, destinationFor(input.second, input.third))
    }

    @Test
    fun otherRoutesAreUntouched() {
        val shop = NavigationFixtures.tillShop
        val cases =
            mapOf(
                "/workspace/item" to Page("/workspace/item"),
                "/workspace/requests_log" to Page("/workspace/requests_log"),
                "/workspace/till" to Till("/workspace/till"),
            )
        for ((route, expected) in cases) assertEquals(route, expected, destinationFor(shop, route))
    }

    @Test
    fun theApprovalsTabOpensTheApprovalsPage() {
        val shop = NavigationFixtures.tillShop
        val tab = barTabs(shop, "Today").first { it.label == null }
        assertEquals(ApprovalsPage, destinationFor(shop, tab))
    }
}
