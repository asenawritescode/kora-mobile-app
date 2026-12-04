package com.kora.mobile.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.kora.mobile.feature.signin.SignInRoute
import com.kora.mobile.feature.till.TillRoute
import com.kora.mobile.feature.today.TodayRoute

/**
 * Every destination of the app. Each one calls a `<Name>Route` composable of its feature package, so tickets that
 * build a screen replace that file and not this one. System Back walks the stack. Destinations whose screens are
 * built in the frame package show an empty page until the frame assembly (C10) wires them.
 */
@Composable
fun ZanaNavHost(
    navController: NavHostController,
    startDestination: Any,
    modifier: Modifier = Modifier,
) {
    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        composable<SignIn> { SignInRoute() }
        composable<Till> { entry -> TillRoute(route = entry.toRoute<Till>().route) }
        composable<Today> { TodayRoute() }
        composable<Page> { EmptyPage() }
        composable<Menu> { EmptyPage() }
        composable<Profile> { EmptyPage() }
        composable<Notifications> { EmptyPage() }
        composable<Search> { EmptyPage() }
        composable<SignedOut> { EmptyPage() }
        composable<Problem> { EmptyPage() }
    }
}

@Composable
private fun EmptyPage() {
    Box(Modifier.fillMaxSize())
}
