package com.kora.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationModelTest {
    private fun page(
        name: String,
        label: String = name,
        sort: Int? = null,
        child: Boolean = false,
        setup: Boolean = false,
    ) = PageSource(name, name.lowercase(), label, sortOrder = sort, isChild = child, isSetup = setup)

    private fun module(
        id: String,
        vararg pages: PageSource,
        order: Int? = null,
    ) = ModuleSource(
        id,
        id.replaceFirstChar {
            it.uppercase()
        },
        pages.toList(),
        order,
    )

    private fun register(
        id: String,
        module: String,
    ) = ScreenSource(id, id, "/$id", "register", module)

    private fun tabs(input: NavigationInput) = NavigationModel.build(input).tabs.map { "${it.kind}:${it.label}" }

    @Test fun tabRules() {
        val sales = module("sales", page("Order"))
        val stock = module("stock", page("Item"))
        val people = module("people", page("Staff"))
        val tax = module("tax", page("Return"))
        val rest = module("rest", page("Dish"))
        listOf(
            "no data" to (NavigationInput(emptyList()) to emptyList()),
            "register comes first even in a later module" to
                (
                    NavigationInput(listOf(sales, stock), views = listOf(register("till", "stock"))) to
                        listOf("Register:Till", "Module:Sales")
                ),
            "two registers, then approvals, then one module" to
                (
                    NavigationInput(
                        listOf(sales, stock, people),
                        views = listOf(register("a", "sales"), register("b", "stock")),
                        supportsApprovals = true,
                    ) to
                        listOf("Register:A", "Register:B", "Approvals:null", "Module:People")
                ),
            "five modules fill four tabs" to
                (
                    NavigationInput(listOf(sales, stock, people, tax, rest)) to
                        listOf("Module:People", "Module:Rest", "Module:Sales", "Module:Stock")
                ),
            "approvals without a count has no badge" to
                (NavigationInput(listOf(sales), supportsApprovals = true) to listOf("Approvals:null", "Module:Sales")),
        ).forEach { (name, case) -> assertEquals(name, case.second, tabs(case.first)) }
    }

    @Test fun approvalLabelsAndBadges() {
        val input = NavigationInput(emptyList(), supportsApprovals = true)
        listOf(
            ApprovalCount(0, false) to null,
            ApprovalCount(7, false) to "7",
            ApprovalCount(25, true) to "25+",
        ).forEach { (count, badge) ->
            val frame = NavigationModel.build(input.copy(approvals = count))
            assertEquals(badge, frame.tabs.single().badge)
        }
    }

    @Test fun menuOrderingHidesChildrenSetupAndSettings() {
        val frame =
            NavigationModel.build(
                NavigationInput(
                    listOf(
                        module(
                            "b",
                            page("Two", sort = 2),
                            page("One", sort = 1),
                            page("Line", child = true),
                            page("Prep", setup = true),
                            page("Unsorted"),
                            page("B Settings", "B Settings"),
                            order = 2,
                        ),
                        module("a", page("Alpha"), order = 1),
                    ),
                ),
            )
        assertEquals(listOf("A", "B"), frame.menu.map { it.label })
        assertEquals(listOf("One", "Two", "Unsorted"), frame.menu[1].items.map { it.label })
    }

    @Test fun humanizeReadsIdentifiers() {
        listOf(
            "work_order" to "Work Order",
            "WorkOrder" to "Work Order",
            "sales-api" to "Sales API",
            "HTTPServer" to "HTTP Server",
        ).forEach { (raw, expected) -> assertEquals(raw, expected, NavigationModel.humanize(raw)) }
    }

    @Test fun routesAreEncodedAndPrefixed() {
        listOf(
            "/till" to "/workspace/till",
            "till/" to "/workspace/till",
            "/workspace/till" to "/workspace/till",
            "/" to "/workspace",
        ).forEach { (raw, expected) -> assertEquals(raw, expected, NavigationModel.workspaceRoute(raw)) }
    }

    @Test fun navigationRoutesMapToTheManifestRouteStudioAsksFor() {
        listOf(
            "/workspace/sell" to "/sell",
            "/sell" to "/sell",
            "sell" to "/sell",
            "/workspace/sell/" to "/sell",
            "/s/shop-a/workspace/sell" to "/sell",
            "/s/shop-a/sell" to "/sell",
            "/workspace/sell?x=1" to "/sell",
            "/workspace/self-serve" to "/self-serve",
            "/workspace" to "/",
        ).forEach { (raw, expected) -> assertEquals(raw, expected, NavigationModel.manifestRoute(raw)) }
        // What the frame opens is the prefixed form of what the Engine publishes.
        assertEquals("/sell", NavigationModel.manifestRoute(NavigationModel.workspaceRoute("/sell")))
    }
}
