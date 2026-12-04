package com.kora.mobile.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.kora.mobile.di.AppContainer
import com.kora.mobile.di.LocalAppContainer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ZanaNavHostTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(start: Any): NavHostController {
        lateinit var controller: NavHostController
        rule.setContent {
            controller = rememberNavController()
            CompositionLocalProvider(LocalAppContainer provides AppContainer(rule.activity, canSync = { false })) {
                ZanaNavHost(controller, start)
            }
        }
        rule.waitForIdle()
        return controller
    }

    private fun systemBack() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    @Test
    fun pageThenTillThenSystemBackReturnsToPage() {
        val controller = show(Page(HOME_ROUTE))
        assertTrue(controller.currentDestination!!.hasRoute<Page>())

        rule.runOnUiThread { controller.navigate(Till("/workspace/till")) }
        rule.waitForIdle()
        assertTrue(controller.currentDestination!!.hasRoute<Till>())

        systemBack()
        assertTrue(controller.currentDestination!!.hasRoute<Page>())
        assertEquals(HOME_ROUTE, controller.currentBackStackEntry!!.toRoute<Page>().route)
    }

    @Test
    fun opensOnTheDestinationGivenByTheSession() {
        assertTrue(show(SignIn).currentDestination!!.hasRoute<SignIn>())
    }

    @Test
    fun todayIsADestinationOfTheNavHost() {
        val controller = show(Today)
        assertTrue(controller.currentDestination!!.hasRoute<Today>())

        rule.runOnUiThread { controller.navigate(Page(HOME_ROUTE)) }
        rule.waitForIdle()
        systemBack()
        assertTrue(controller.currentDestination!!.hasRoute<Today>())
    }
}
