package com.kora.mobile.navigation

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.kora.mobile.feature.signin.SignInRoute

/**
 * Every destination of the app. Each one calls a `<Name>Route` composable of its feature package, so tickets that
 * build a screen replace that file and not this one. System Back walks the stack. Destinations built in the frame
 * package come from [pages]; [todayActions] are the top bar buttons Today places in its own bar.
 */
@Composable
fun ZanaNavHost(
    navController: NavHostController,
    startDestination: Any,
    modifier: Modifier = Modifier,
    pages: FramePages = FramePages(),
    todayActions: @Composable RowScope.() -> Unit = {},
) {
    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        composable<SignIn> { SignInRoute() }
        composable<Till> { entry -> pages.till(entry.toRoute<Till>()) }
        composable<Today> { pages.today(todayActions) }
        composable<Page> { entry -> pages.page(entry.toRoute<Page>()) }
        composable<Menu> { pages.menu() }
        composable<Profile> { pages.profile() }
        composable<Notifications> { pages.notifications() }
        composable<Search> { pages.search() }
        composable<PayOutApprovalsPage> { pages.payOutApprovals() }
        composable<SignedOut> { EmptyPage() }
        composable<Problem> { entry -> pages.problem(entry.toRoute<Problem>()) }
    }
}
