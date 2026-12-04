package com.kora.mobile.domain

/** Where a person lands after sign-in: the till (one tap to the sale screen) or Today. */
sealed interface StartPlace {
    data class Till(
        val route: String,
    ) : StartPlace

    data object Today : StartPlace
}

/** One slot of the navigation bar: the Today tab, or a tab the Engine gave. */
sealed interface BarTab {
    data object Today : BarTab

    data class Nav(
        val tab: NavTab,
    ) : BarTab
}

/**
 * A person with a till (a navigation view of layout type `register`) starts on it; everyone else starts on Today.
 * Reads only the [FrameModel]: no role, module or record name is looked at.
 */
fun startRoute(model: FrameModel): StartPlace {
    val till = model.tabs.firstOrNull { it.kind == TabKind.Register } ?: return StartPlace.Today
    return StartPlace.Till(till.route)
}

/**
 * The navigation bar with Today added for everyone: Today first, then the person's tabs. A person with a till keeps
 * the till first and Today second. The bar holds at most [NavigationModel.MAX_TABS]; the last tab gives way.
 */
fun tabsWithToday(model: FrameModel): List<BarTab> {
    val till = model.tabs.firstOrNull { it.kind == TabKind.Register }
    val others = model.tabs.filter { it != till }.map { BarTab.Nav(it) }
    val bar =
        if (till == null) {
            listOf<BarTab>(BarTab.Today) + others
        } else {
            listOf(BarTab.Nav(till), BarTab.Today) + others
        }
    return bar.take(NavigationModel.MAX_TABS)
}
