package com.kora.mobile.frame

import com.kora.mobile.data.EngineFrameSources
import com.kora.mobile.data.NotificationItem
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.MenuItem
import com.kora.mobile.domain.NotificationKind
import com.kora.mobile.navigation.Page
import com.kora.mobile.navigation.Till
import com.kora.mobile.navigation.Today
import org.junit.Assert.assertEquals
import org.junit.Test

class FrameChromeTest {
    private val wording = NotificationWording("Something changed", "Update received") { "5 min ago" }

    private fun labels(model: FrameModel) = barTabs(model, "Today").map { it.label ?: "(approvals)" }

    @Test
    fun barHoldsTodayThenTheRolesTabsAndTheTillStaysFirst() {
        val cases =
            listOf(
                "till shop" to (NavigationFixtures.tillShop to listOf("Till", "Today", "(approvals)", "Stock")),
                "no-till shop" to (NavigationFixtures.noTillShop to listOf("Today", "Sales", "Stock")),
            )
        for ((name, case) in cases) assertEquals(name, case.second, labels(case.first))
    }

    @Test
    fun routesOpenTheTillForRegistersAndPagesForTheRest() {
        val till = NavigationFixtures.tillShop
        val cases =
            listOf(
                Triple("register route", till, "/workspace/till") to Till("/workspace/till"),
                Triple("module page", till, "/workspace/item") to Page("/workspace/item"),
                Triple("no till in the shop", NavigationFixtures.noTillShop, "/workspace/till") to
                    Page("/workspace/till"),
            )
        for ((input, expected) in cases) assertEquals(input.first, expected, destinationFor(input.second, input.third))
        assertEquals(Today, destinationFor(till, barTabs(till, "Today")[1]))
    }

    @Test
    fun pageTitleComesFromTheTabThenTheMenuThenTheRoute() {
        val model = NavigationFixtures.tillShop
        val cases =
            mapOf(
                "/workspace/till" to "Till",
                "/workspace/requests" to "Approvals page",
                "/workspace/item" to "Item",
                "/workspace/sales_invoice" to "Sales Invoice",
                "/workspace/work_order" to "Work Order",
            )
        for ((route, title) in cases) assertEquals(route, title, pageTitle(model, route, "Approvals page"))
    }

    @Test
    fun createPermissionIsAskedOnlyForARecordTypePage() {
        val cases =
            mapOf(
                "/workspace/Sales%20Invoice" to "Sales Invoice",
                "/workspace/item" to "item",
                "/workspace" to null,
                "/workspace/item/new" to null,
                "/elsewhere/item" to null,
            )
        for ((route, resource) in cases) assertEquals(route, resource, EngineFrameSources.resourceOf(route))
    }

    @Test
    fun feedRowsUseTheEnginesWordsThenStudiosFallbacks() {
        fun item(
            type: String = "change",
            title: String? = null,
            message: String? = null,
            doctype: String? = null,
            docName: String? = null,
            read: Boolean = false,
        ) = NotificationItem("1", type, title, message, doctype, docName, "update", 0L, read)

        val cases =
            listOf(
                item(title = "Low stock", message = "Item A is low") to ("Low stock" to "Item A is low"),
                item(docName = "SINV-0001", doctype = "sales_invoice") to ("SINV-0001" to "Sales Invoice"),
                item() to ("Something changed" to "Update received"),
            )
        for ((input, words) in cases) {
            val row = input.toRow(wording)
            assertEquals(words, row.title to row.detail)
            assertEquals("5 min ago", row.time)
        }
        assertEquals(false, item(read = true).toRow(wording).unread)
        assertEquals(NotificationRowKind.Stock, item(type = "stock.low").toRow(wording).kind)
        assertEquals(NotificationKind.entries.size, NotificationRowKind.entries.size)
    }

    @Test
    fun searchFindsPagesByNameOnceEach() {
        val pages = searchablePages(NavigationFixtures.tillShop)
        assertEquals(pages.map { it.route }.distinct(), pages.map { it.route })
        val cases =
            mapOf(
                "" to pages,
                "  ITEM " to pages.filter { it.label.contains("item", true) },
                "zzz" to emptyList<MenuItem>(),
            )
        for ((query, expected) in cases) assertEquals(query, expected, matchingPages(pages, query))
    }
}
