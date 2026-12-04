package com.kora.mobile.feature.signin

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kora.mobile.data.SignInFailure
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.components.LocalStaticSpinner
import com.kora.mobile.design.theme.ZanaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class SignInScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val opened = mutableListOf<String>()

    private fun actions(viewModelActions: SignInActions? = null) =
        viewModelActions
            ?: SignInActions(
                onEmailChange = {},
                onPasswordChange = {},
                onTogglePassword = {},
                onContinue = {},
                onChangeEmail = {},
                onForgotPassword = { opened += "reset" },
                onCreateWorkspace = { opened += "create" },
                onPrivacy = { opened += "privacy" },
                onHelp = { opened += "help" },
            )

    private fun show(state: SignInUiState) =
        rule.setContent {
            ZanaTheme(dark = false) {
                CompositionLocalProvider(LocalStaticSpinner provides true) { SignInScreen(state, actions()) }
            }
        }

    @Test fun emailStepOffersContinueAndCreateButNotForgotPassword() {
        show(SignInUiState())
        rule.onNodeWithText("Sign in to Zana").assertIsDisplayed()
        rule.onNodeWithText("Continue").assertIsDisplayed()
        rule.onNodeWithText("Create one").performClick()
        rule.onNodeWithText("Forgot password?").assertDoesNotExist()
        assertEquals(listOf("create"), opened)
    }

    @Test fun passwordStepShowsTheEmailWithChangeAndOpensTheResetPage() {
        show(SignInUiState(step = SignInStep.Password, email = "owner@shop.co.ke"))
        rule.onNodeWithText("owner@shop.co.ke").assertIsDisplayed()
        rule.onNodeWithText("Change").assertIsDisplayed()
        rule.onNodeWithText("Create one").assertDoesNotExist()
        rule.onNodeWithText("Forgot password?").performClick()
        assertEquals(listOf("reset"), opened)
    }

    @Test fun footerLinksOpen() {
        show(SignInUiState())
        rule.onNodeWithText("Privacy and terms").performClick()
        rule.onNodeWithText("Help").performClick()
        assertEquals(listOf("privacy", "help"), opened)
    }

    @Test fun hiddenPasswordOffersToShowIt() {
        show(SignInUiState(step = SignInStep.Password, passwordShown = false))
        rule.onNodeWithContentDescription("Show password").assertIsDisplayed()
    }

    @Test fun shownPasswordOffersToHideIt() {
        show(SignInUiState(step = SignInStep.Password, passwordShown = true))
        rule.onNodeWithContentDescription("Hide password").assertIsDisplayed()
    }

    @Test fun fieldErrorIsShownUnderTheFieldAndFocusMovesToIt() {
        var state by mutableStateOf(SignInUiState())
        rule.setContent { ZanaTheme(dark = false) { SignInScreen(state, actions()) } }
        state = state.copy(fieldError = SignInFieldError.EmailInvalid, attempt = 1)
        rule.onAllNodesWithText("Use the form name@example.com.").onFirst().assertExists()
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test fun offlineNoticeAndFormAlertAreSeparate() {
        show(SignInUiState(step = SignInStep.Password, failure = SignInFailure.Offline))
        rule.onNodeWithText("Connect to sign in.", substring = true).assertIsDisplayed()
        rule.onNodeWithText("That didn’t work.", substring = true).assertDoesNotExist()
    }

    @Test fun busyShowsTheBusyLabelAndLocksTheField() {
        show(SignInUiState(step = SignInStep.Password, busy = true))
        rule.onNodeWithText("Signing in…").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).assertDoesNotExist()
    }
}
