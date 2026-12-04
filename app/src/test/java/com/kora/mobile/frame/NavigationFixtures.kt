package com.kora.mobile.frame

import com.kora.mobile.domain.ApprovalCount
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.ModuleSource
import com.kora.mobile.domain.NavigationInput
import com.kora.mobile.domain.NavigationModel
import com.kora.mobile.domain.PageSource
import com.kora.mobile.domain.ScreenSource

/** Two shops the frame must handle: one with a till register and approvals, one without a till. */
internal object NavigationFixtures {
    private val sales =
        ModuleSource(
            module = "tenant.sales",
            label = "Sales",
            pages = listOf(PageSource("sales_invoice", "sales_invoice", "Sales Invoice")),
            order = 0,
        )
    private val stock =
        ModuleSource(
            module = "stock",
            label = "Stock",
            pages = listOf(PageSource("item", "item", "Item")),
            order = 1,
            icon = "Boxes",
        )

    /** A till shop: the till register is the first tab; approvals show a count of 3. */
    val tillShop: FrameModel by lazy {
        NavigationModel.build(
            NavigationInput(
                modules = listOf(sales, stock),
                views = listOf(ScreenSource("till", "Till", "/till", "register", "tenant.sales", icon = "cart")),
                isAdmin = true,
                supportsApprovals = true,
                approvals = ApprovalCount(count = 3, more = false),
            ),
        )
    }

    /** A shop with no till: two module tabs and no approvals inbox. */
    val noTillShop: FrameModel by lazy {
        NavigationModel.build(NavigationInput(modules = listOf(stock, sales)))
    }
}
