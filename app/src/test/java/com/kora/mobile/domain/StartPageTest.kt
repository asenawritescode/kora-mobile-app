package com.kora.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StartPageTest {
    private fun register(route: String) = NavTab(TabKind.Register, "Till", route)

    private fun module(route: String) = NavTab(TabKind.Module, route.trimStart('/'), route)

    private fun approvals(badge: String? = null) =
        NavTab(
            TabKind.Approvals,
            null,
            "/workspace/requests",
            badge = badge,
        )

    private fun frame(vararg tabs: NavTab) = FrameModel(tabs.toList(), emptyList(), null, null, false)

    private fun barLabels(model: FrameModel): List<String> =
        tabsWithToday(model).map {
            when (it) {
                BarTab.Today -> "Today"
                is BarTab.Nav -> it.tab.route
            }
        }

    private val cashier = frame(register("/workspace/till"))
    private val ownerWithTill =
        frame(register("/workspace/till"), module("/workspace/sales"), module("/workspace/stock"))
    private val ownerNoTill = frame(module("/workspace/sales"), module("/workspace/stock"), approvals("3"))
    private val bookkeeper = frame(module("/workspace/tax"), approvals("3"))
    private val fourModules =
        frame(module("/workspace/a"), module("/workspace/b"), module("/workspace/c"), module("/workspace/d"))
    private val tillFourModules =
        frame(
            register("/workspace/till"),
            module("/workspace/b"),
            module("/workspace/c"),
            module("/workspace/d"),
        )
    private val tillListedLast = frame(module("/workspace/sales"), register("/workspace/till"))

    @Test fun startPlace() {
        listOf(
            "cashier starts on the till" to (cashier to StartPlace.Till("/workspace/till")),
            "owner with a till starts on the till" to (ownerWithTill to StartPlace.Till("/workspace/till")),
            "owner without a till starts on Today" to (ownerNoTill to StartPlace.Today),
            "bookkeeper starts on Today" to (bookkeeper to StartPlace.Today),
            "empty navigation starts on Today" to (FrameModel.EMPTY to StartPlace.Today),
        ).forEach { (name, case) -> assertEquals(name, case.second, startRoute(case.first)) }
    }

    @Test fun barWithToday() {
        listOf(
            "cashier: till, then Today" to (cashier to listOf("/workspace/till", "Today")),
            "owner with a till: till, Today, then modules" to
                (ownerWithTill to listOf("/workspace/till", "Today", "/workspace/sales", "/workspace/stock")),
            "owner without a till: Today first" to
                (ownerNoTill to listOf("Today", "/workspace/sales", "/workspace/stock", "/workspace/requests")),
            "bookkeeper: Today first" to (bookkeeper to listOf("Today", "/workspace/tax", "/workspace/requests")),
            "empty navigation: Today only" to (FrameModel.EMPTY to listOf("Today")),
            "full bar: the last tab gives way to Today" to
                (fourModules to listOf("Today", "/workspace/a", "/workspace/b", "/workspace/c")),
            "full bar with a till: till and Today keep their places" to
                (tillFourModules to listOf("/workspace/till", "Today", "/workspace/b", "/workspace/c")),
            "till listed last still comes first" to
                (tillListedLast to listOf("/workspace/till", "Today", "/workspace/sales")),
        ).forEach { (name, case) -> assertEquals(name, case.second, barLabels(case.first)) }
    }

    @Test fun barNeverExceedsFourTabs() {
        listOf(cashier, ownerWithTill, ownerNoTill, bookkeeper, fourModules, tillFourModules).forEach { model ->
            assertTrue(tabsWithToday(model).size <= NavigationModel.MAX_TABS)
        }
    }
}
