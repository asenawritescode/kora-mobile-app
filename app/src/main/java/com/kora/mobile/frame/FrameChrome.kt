package com.kora.mobile.frame

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.kora.mobile.R
import com.kora.mobile.domain.BarTab
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.NavTab
import com.kora.mobile.domain.NavigationModel
import com.kora.mobile.domain.TabKind
import com.kora.mobile.domain.tabsWithToday
import com.kora.mobile.navigation.ApprovalRequestPage
import com.kora.mobile.navigation.ApprovalsPage
import com.kora.mobile.navigation.Menu
import com.kora.mobile.navigation.Notifications
import com.kora.mobile.navigation.Page
import com.kora.mobile.navigation.PayOutApprovalsPage
import com.kora.mobile.navigation.Problem
import com.kora.mobile.navigation.Profile
import com.kora.mobile.navigation.Record
import com.kora.mobile.navigation.RecordForm
import com.kora.mobile.navigation.Search
import com.kora.mobile.navigation.Till
import com.kora.mobile.navigation.Today

/** The route the Today tab carries in the bar. It never starts with `/workspace`, so no Engine route can equal it. */
internal const val TODAY_TAB_ROUTE = "today"

/** Which parts of the frame a destination shows around its content. */
internal data class Chrome(
    val topBar: Boolean = false,
    val bar: Boolean = false,
    val actions: Boolean = false,
    val back: Boolean = false,
    val newButton: Boolean = false,
    val ownTopBar: Boolean = false,
)

/**
 * The frame around each destination. Menu, Search, sign-in, the till, a record and its form are full screen:
 * the till draws its own
 * header with Back and, as on the WS-Till board, no bottom bar. Pushed pages show Up. Today draws its own top bar
 * ([Chrome.ownTopBar]), so the frame draws none and leaves it the status bar space.
 */
internal fun chromeOf(destination: NavDestination?): Chrome =
    when {
        destination == null -> Chrome()
        destination.hasRoute<Today>() -> Chrome(bar = true, actions = true, ownTopBar = true)
        destination.hasRoute<Page>() -> Chrome(topBar = true, bar = true, actions = true, newButton = true)
        destination.hasRoute<ApprovalsPage>() -> Chrome(topBar = true, bar = true, actions = true)
        destination.hasRoute<Problem>() -> Chrome(bar = true)
        destination.isPushed -> Chrome(topBar = true, back = true)
        destination.hasRoute<Menu>() ||
            destination.hasRoute<Search>() ||
            destination.hasRoute<Till>() ||
            destination.hasRoute<Record>() ||
            destination.hasRoute<RecordForm>() -> Chrome()
        else -> Chrome()
    }

/** Pages opened from another page: they show a top bar with Up and no bar. */
private val NavDestination.isPushed: Boolean
    get() =
        hasRoute<Profile>() ||
            hasRoute<Notifications>() ||
            hasRoute<ApprovalRequestPage>() ||
            hasRoute<PayOutApprovalsPage>()

/** The bar route a back stack entry selects: the Today tab, or the page or till route it shows. */
internal fun NavBackStackEntry.barRoute(): String? =
    when {
        destination.hasRoute<Today>() -> TODAY_TAB_ROUTE
        destination.hasRoute<Page>() -> toRoute<Page>().route
        destination.hasRoute<ApprovalsPage>() -> NavigationModel.APPROVALS_ROUTE
        destination.hasRoute<Till>() -> toRoute<Till>().route
        else -> null
    }

/** The route of the page a back stack entry shows, or null when it shows something else. */
internal fun NavBackStackEntry.pageRoute(): String? = if (destination.hasRoute<Page>()) toRoute<Page>().route else null

/** The title of a destination whose name never changes; empty for the ones that draw their own heading. */
@Composable
internal fun fixedTitle(destination: NavDestination?): String =
    when {
        destination == null -> ""
        destination.hasRoute<Today>() -> stringResource(R.string.shell_today)
        destination.hasRoute<Profile>() -> stringResource(R.string.menu_profile)
        destination.hasRoute<Notifications>() -> stringResource(R.string.shell_notifications)
        destination.hasRoute<PayOutApprovalsPage>() -> stringResource(R.string.payout_page_title)
        destination.hasRoute<ApprovalsPage>() -> stringResource(R.string.frame_tab_approvals)
        destination.hasRoute<ApprovalRequestPage>() -> stringResource(R.string.approvals_request_title)
        else -> ""
    }

/** The bar: H1's tabs with Today added, as bar tabs. */
internal fun barTabs(
    model: FrameModel,
    todayLabel: String,
): List<NavTab> =
    tabsWithToday(model).map { slot ->
        when (slot) {
            BarTab.Today -> NavTab(TabKind.Module, todayLabel, TODAY_TAB_ROUTE, icon = "today")
            is BarTab.Nav -> slot.tab
        }
    }

/**
 * Where a page route opens: the till for a register tab; the approvals inbox for Studio's system route
 * `/workspace/requests` when the workspace publishes the inbox (it is not a record type, so it has no schema or
 * manifest); otherwise a page. This is the one place that route is matched; it is the same path Studio's router
 * registers for the inbox, and the one the Approvals tab and the Menu row already carry.
 */
internal fun destinationFor(
    model: FrameModel,
    route: String,
): Any =
    when {
        model.tabs.any { it.kind == TabKind.Register && it.route == route } -> Till(route)
        NavigationModel.isApprovalsRoute(route) && model.offersApprovals -> ApprovalsPage
        else -> Page(route)
    }

/** Where a bar tab opens. */
internal fun destinationFor(
    model: FrameModel,
    tab: NavTab,
): Any = if (tab.route == TODAY_TAB_ROUTE) Today else destinationFor(model, tab.route)

/**
 * The title of the page at [route]: the Menu row's name, else the bar tab's, else the last part of the route made
 * readable. [approvals] names the approvals tab, which the Engine leaves unnamed.
 */
internal fun pageTitle(
    model: FrameModel,
    route: String,
    approvals: String,
): String {
    val row = model.menu.flatMap { it.items }.firstOrNull { it.route == route }
    if (row != null) return row.label
    val tab = model.tabs.firstOrNull { it.route == route }
    return tab?.label ?: tab?.let { approvals } ?: NavigationModel.humanize(route.trimEnd('/').substringAfterLast('/'))
}

/** Opens a tab: keeps one copy of each tab and restores what it showed, like a standard bar. */
internal fun NavHostController.openTab(destination: Any) =
    navigate(destination) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

/** Opens a page chosen in [T] (the Menu or the search); Back then returns to where [T] was opened from. */
internal inline fun <reified T : Any> NavHostController.openLeaving(destination: Any) =
    navigate(destination) {
        popUpTo<T> { inclusive = true }
        launchSingleTop = true
    }
