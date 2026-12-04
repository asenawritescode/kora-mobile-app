package com.kora.mobile.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.kora.mobile.design.components.zanaAnimationsEnabled
import com.kora.mobile.design.theme.ZanaMotion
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
    val animated = zanaAnimationsEnabled()
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { pageEnter(animated) },
        exitTransition = { pageExit(animated) },
        popEnterTransition = { pageEnter(animated) },
        popExitTransition = { pageExit(animated) },
    ) {
        composable<SignIn> { SignInRoute() }
        composable<Till> { entry -> pages.till(entry.toRoute<Till>()) }
        composable<Today> { pages.today(todayActions) }
        composable<Page> { entry -> pages.page(entry.toRoute<Page>()) }
        composable<Record> { entry -> pages.record(entry.toRoute<Record>()) }
        composable<RecordForm> { entry -> pages.recordForm(entry.toRoute<RecordForm>()) }
        composable<Menu> { pages.menu() }
        composable<Profile> { pages.profile() }
        composable<Notifications> { pages.notifications() }
        composable<Search> { pages.search() }
        composable<ApprovalsPage> { pages.approvals() }
        composable<ApprovalRequestPage> { entry -> pages.approvalRequest(entry.toRoute<ApprovalRequestPage>()) }
        composable<PayOutApprovalsPage> { pages.payOutApprovals() }
        composable<SignedOut> { EmptyPage() }
        composable<Problem> { entry -> pages.problem(entry.toRoute<Problem>()) }
    }
}

/** Page changes fade over [ZanaMotion.QUICK_MILLIS]. There is no slide. */
internal fun pageFadeSpec(): FiniteAnimationSpec<Float> = tween(ZanaMotion.QUICK_MILLIS, easing = ZanaMotion.easing)

/** Incoming page: a quick fade, or no animation when the system has animations off. */
internal fun pageEnter(animated: Boolean): EnterTransition =
    if (animated) fadeIn(pageFadeSpec()) else EnterTransition.None

/** Outgoing page: a quick fade, or no animation when the system has animations off. */
internal fun pageExit(animated: Boolean): ExitTransition =
    if (animated) fadeOut(pageFadeSpec()) else ExitTransition.None
