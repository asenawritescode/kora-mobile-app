package com.kora.mobile.frame

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.ZanaThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProfilePageTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(
        state: ProfileUiState = signedIn,
        onTheme: (ZanaThemeMode) -> Unit = {},
        onHelp: () -> Unit = {},
        onSignOut: () -> Unit = {},
    ) = compose.setContent {
        ZanaTheme(dark = false) { ProfilePage(state, onTheme, onHelp, onSignOut) }
    }

    @Test
    fun showsPersonThemeHelpAndSignOutAndNothingElse() {
        show()
        listOf(
            "Amina Wanjiru",
            "amina@example.com",
            "Owner",
            "Theme",
            "System",
            "Light",
            "Dark",
            "Help and support",
            "Sign out",
        ).forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        listOf("Language", "Biometric unlock").forEach {
            compose.onNodeWithText(it, substring = true).assertDoesNotExist()
        }
    }

    @Test
    fun hidesTheRolePillWhenThereIsNoRole() {
        show(state = signedIn.copy(role = ""))
        compose.onNodeWithText("Owner").assertDoesNotExist()
    }

    @Test
    fun choosingAThemeReportsIt() {
        val chosen = mutableListOf<ZanaThemeMode>()
        show(onTheme = { chosen += it })
        compose.onNodeWithText("Dark").performClick()
        compose.onNodeWithText("Light").performClick()
        compose.onNodeWithText("System").performClick()
        assertEquals(listOf(ZanaThemeMode.Dark, ZanaThemeMode.Light, ZanaThemeMode.System), chosen)
    }

    @Test
    fun helpAndSignOutReportPresses() {
        var help = 0
        var signOut = 0
        show(onHelp = { help++ }, onSignOut = { signOut++ })
        compose.onNodeWithText("Help and support").performClick()
        compose.onNodeWithText("Sign out").performClick()
        assertEquals(1, help)
        assertEquals(1, signOut)
    }

    private companion object {
        val signedIn =
            ProfileUiState(
                name = "Amina Wanjiru",
                email = "amina@example.com",
                role = "Owner",
                themeMode = ZanaThemeMode.Light,
            )
    }
}
