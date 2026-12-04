package com.kora.mobile.feature.states

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LoadErrorPageTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun offersSignInAgainOnlyWhenTheCallerGivesAWayToDoIt() {
        var signedInAgain = 0
        compose.setContent { ZanaTheme(dark = false) { LoadErrorPage("NAV-1", {}, onSignIn = { signedInAgain++ }) } }
        compose.onNodeWithText("Retry").assertIsDisplayed()
        compose.onNodeWithText("Sign in again").performClick()
        assertEquals(1, signedInAgain)
    }

    @Test
    fun hasNoSignInButtonByDefault() {
        compose.setContent { ZanaTheme(dark = false) { LoadErrorPage("NAV-1", {}) } }
        compose.onNodeWithText("Retry").assertIsDisplayed()
        compose.onNodeWithText("Sign in again").assertDoesNotExist()
    }
}
