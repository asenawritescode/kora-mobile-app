package com.kora.mobile.feature.signin

import com.kora.mobile.data.CodeRequestResult
import com.kora.mobile.data.SessionState
import com.kora.mobile.data.SessionUser
import com.kora.mobile.data.SignInFailure
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SignInViewModelTest {
    private class FakeSession(
        private val answer: (MutableStateFlow<SessionState>) -> Unit = { it.value = SessionState.SignedOut },
    ) : SigningIn {
        override val state: StateFlow<SessionState> get() = mutable
        private val mutable = MutableStateFlow<SessionState>(SessionState.SignedOut)
        val calls = mutableListOf<Pair<String, String>>()
        val codeCalls = mutableListOf<Pair<String, String>>()
        val requests = mutableListOf<String>()
        var codeRequestAnswer: CodeRequestResult = CodeRequestResult.Sent(6)

        override suspend fun signIn(
            email: String,
            password: String,
        ) {
            calls += email to password
            mutable.value = SessionState.Opening
            answer(mutable)
        }

        override suspend fun requestCode(email: String): CodeRequestResult {
            requests += email
            return codeRequestAnswer
        }

        override suspend fun signInWithCode(
            email: String,
            code: String,
        ) {
            codeCalls += email to code
            mutable.value = SessionState.Opening
            answer(mutable)
        }

        fun set(state: SessionState) {
            mutable.value = state
        }
    }

    private val dispatcher = UnconfinedTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModelAtPassword(
        session: FakeSession,
        email: String = " owner@shop.co.ke ",
    ) = SignInViewModel(session).also {
        it.onEmailChange(email)
        it.onContinue()
    }

    @Test fun emailIsCheckedBeforeTheNextStep() {
        val cases =
            listOf(
                "" to SignInFieldError.EmailEmpty,
                "   " to SignInFieldError.EmailEmpty,
                "owner" to SignInFieldError.EmailInvalid,
                "owner@shop" to SignInFieldError.EmailInvalid,
                "own er@shop.co" to SignInFieldError.EmailInvalid,
                "owner@shop.co.ke" to null,
            )
        for ((typed, error) in cases) {
            val viewModel = SignInViewModel(FakeSession())
            viewModel.onEmailChange(typed)
            viewModel.onContinue()
            val state = viewModel.state.value
            assertEquals(typed, error, state.fieldError)
            assertEquals(typed, if (error == null) SignInStep.Password else SignInStep.Email, state.step)
        }
    }

    @Test fun typingClearsTheFieldError() {
        val viewModel = SignInViewModel(FakeSession())
        viewModel.onContinue()
        assertEquals(SignInFieldError.EmailEmpty, viewModel.state.value.fieldError)
        viewModel.onEmailChange("o")
        assertNull(viewModel.state.value.fieldError)
    }

    @Test fun everyPressCountsSoTheScreenCanMoveFocus() {
        val viewModel = SignInViewModel(FakeSession())
        viewModel.onContinue()
        viewModel.onContinue()
        assertEquals(2, viewModel.state.value.attempt)
    }

    @Test fun emptyPasswordIsRefusedWithoutAsking() {
        val session = FakeSession()
        val viewModel = viewModelAtPassword(session)
        viewModel.onContinue()
        assertEquals(SignInFieldError.PasswordEmpty, viewModel.state.value.fieldError)
        assertTrue(session.calls.isEmpty())
    }

    @Test fun signsInWithTheTrimmedEmailAndThePassword() {
        val session = FakeSession()
        val viewModel = viewModelAtPassword(session)
        viewModel.onPasswordChange("secret one")
        viewModel.onContinue()
        assertEquals(listOf("owner@shop.co.ke" to "secret one"), session.calls)
    }

    @Test fun answersMapToWhatTheScreenShows() {
        val cases =
            listOf(
                SessionState.Failed(SignInFailure.WrongDetails) to { s: SignInUiState ->
                    s.formFailure == SignInFailure.WrongDetails && !s.offline
                },
                SessionState.Failed(SignInFailure.NoWorkspace) to { s -> s.formFailure == SignInFailure.NoWorkspace },
                SessionState.Failed(SignInFailure.Unavailable) to { s -> s.formFailure == SignInFailure.Unavailable },
                SessionState.Failed(SignInFailure.Unexpected) to { s -> s.formFailure == SignInFailure.Unexpected },
                SessionState.Failed(SignInFailure.Offline) to { s -> s.offline && s.formFailure == null },
                SessionState.Preparing to { s -> s.preparing && s.failure == null },
                SessionState.Opening to { s -> s.busy },
            )
        for ((answer, check) in cases) {
            val session = FakeSession { it.value = answer }
            val viewModel = viewModelAtPassword(session)
            viewModel.onPasswordChange("pw")
            viewModel.onContinue()
            assertTrue("$answer ${viewModel.state.value}", check(viewModel.state.value))
        }
    }

    @Test fun whatWasTypedStaysAfterBeingOffline() {
        val session = FakeSession { it.value = SessionState.Failed(SignInFailure.Offline) }
        val viewModel = viewModelAtPassword(session)
        viewModel.onPasswordChange("pw")
        viewModel.onContinue()
        val state = viewModel.state.value
        assertEquals("owner@shop.co.ke", state.email)
        assertEquals("pw", state.password)
        assertEquals(SignInStep.Password, state.step)
    }

    @Test fun anOldFailureIsNotShownBeforeThisScreenAsks() {
        val session = FakeSession()
        session.set(SessionState.Failed(SignInFailure.WrongDetails))
        val viewModel = SignInViewModel(session)
        assertNull(viewModel.state.value.failure)
        assertFalse(viewModel.state.value.busy)
    }

    @Test fun aSecondPressWhileBusyDoesNotAskAgain() {
        val session = FakeSession { /* stays Opening */ }
        val viewModel = viewModelAtPassword(session)
        viewModel.onPasswordChange("pw")
        viewModel.onContinue()
        viewModel.onContinue()
        assertEquals(1, session.calls.size)
        assertTrue(viewModel.state.value.busy)
    }

    @Test fun changeEmailGoesBackKeepingTheEmailOnly() {
        val session = FakeSession { it.value = SessionState.Failed(SignInFailure.WrongDetails) }
        val viewModel = viewModelAtPassword(session)
        viewModel.onPasswordChange("pw")
        viewModel.onContinue()
        viewModel.onChangeEmail()
        val state = viewModel.state.value
        assertEquals(SignInStep.Email, state.step)
        assertEquals("owner@shop.co.ke", state.email)
        assertEquals("", state.password)
        assertNull(state.failure)
    }

    @Test fun passwordCanBeShownAndHidden() {
        val viewModel = SignInViewModel(FakeSession())
        viewModel.onTogglePassword()
        assertTrue(viewModel.state.value.passwordShown)
        viewModel.onTogglePassword()
        assertFalse(viewModel.state.value.passwordShown)
    }

    @Test fun afterSigningInAndOutTheEmailIsKeptAndThePasswordIsNot() {
        val session = FakeSession { it.value = SessionState.SignedIn(scope, user) }
        val viewModel = viewModelAtPassword(session)
        viewModel.onPasswordChange("pw")
        viewModel.onContinue()
        session.set(SessionState.SignedOut)
        val state = viewModel.state.value
        assertEquals("owner@shop.co.ke", state.email)
        assertEquals(SignInStep.Password, state.step)
        assertEquals("", state.password)
        assertFalse(state.busy)
        assertNull(state.failure)
    }

    private fun viewModelAtCode(session: FakeSession) = viewModelAtPassword(session).also { it.onSendCode() }

    private fun waitSeconds(seconds: Long) = dispatcher.scheduler.advanceTimeBy(seconds * 1_000 + 1)

    @Test fun emailMeACodeGoesToTheCodeStepAndAsksCloudOnceWithTheTrimmedEmail() {
        val session = FakeSession()
        val state = viewModelAtCode(session).state.value
        assertEquals(SignInStep.Code, state.step)
        assertEquals(listOf("owner@shop.co.ke"), session.requests)
        assertEquals("owner@shop.co.ke", state.email)
        assertFalse(state.resent)
    }

    @Test fun codeIsKeptToDigitsSoAPasteWithSpacesWorks() {
        val session = FakeSession()
        val viewModel = viewModelAtCode(session)
        viewModel.onCodeChange("48 29-1x")
        assertEquals("48291", viewModel.state.value.code)
        assertTrue(session.codeCalls.isEmpty())
    }

    @Test fun aFullCodeSignsInByItselfOnce() {
        val session = FakeSession()
        val viewModel = viewModelAtCode(session)
        viewModel.onCodeChange("482 913")
        viewModel.onCodeChange("4829139")
        assertEquals(listOf("owner@shop.co.ke" to "482913"), session.codeCalls)
    }

    @Test fun signInOnAnEmptyOrShortCodeAsksNothingAndSaysWhy() {
        val session = FakeSession()
        val viewModel = viewModelAtCode(session)
        viewModel.onContinue()
        assertEquals(SignInFieldError.CodeEmpty, viewModel.state.value.fieldError)
        viewModel.onCodeChange("4829")
        viewModel.onContinue()
        assertEquals(SignInFieldError.CodeIncomplete, viewModel.state.value.fieldError)
        assertTrue(session.codeCalls.isEmpty())
    }

    @Test fun wrongAndExpiredCodesAreOneRefusalShownUnderTheFieldAndTypingClearsIt() {
        // Cloud answers both with 401, which the session reports as WrongDetails.
        val session = FakeSession { it.value = SessionState.Failed(SignInFailure.WrongDetails) }
        val viewModel = viewModelAtCode(session)
        viewModel.onCodeChange("482915")
        var state = viewModel.state.value
        assertTrue(state.codeRefused)
        assertNull(state.formFailure)
        assertEquals("482915", state.code)
        viewModel.onCodeChange("48291")
        state = viewModel.state.value
        assertFalse(state.codeRefused)
        assertNull(state.failure)
    }

    @Test fun otherCodeFailuresStayInTheAlertAndOfflineKeepsTheCode() {
        val unavailable = FakeSession { it.value = SessionState.Failed(SignInFailure.Unavailable) }
        val busy = viewModelAtCode(unavailable)
        busy.onCodeChange("482915")
        assertEquals(SignInFailure.Unavailable, busy.state.value.formFailure)
        assertFalse(busy.state.value.codeRefused)

        val offline = FakeSession { it.value = SessionState.Failed(SignInFailure.Offline) }
        val viewModel = viewModelAtCode(offline)
        viewModel.onCodeChange("482915")
        assertTrue(viewModel.state.value.offline)
        assertEquals("482915", viewModel.state.value.code)
    }

    @Test fun aNewCodeWaitsForTheCooldownThenIsAnnounced() {
        val session = FakeSession()
        val viewModel = viewModelAtCode(session)
        assertEquals(30, viewModel.state.value.resendIn)
        viewModel.onSendCode()
        assertEquals(1, session.requests.size)
        waitSeconds(29)
        assertEquals(1, viewModel.state.value.resendIn)
        viewModel.onSendCode()
        assertEquals(1, session.requests.size)
        waitSeconds(1)
        assertEquals(0, viewModel.state.value.resendIn)
        viewModel.onCodeChange("1234")
        viewModel.onSendCode()
        val state = viewModel.state.value
        assertEquals(2, session.requests.size)
        assertTrue(state.resent)
        assertEquals("", state.code)
        assertEquals(30, state.resendIn)
    }

    @Test fun aRefusedRequestShowsWhyAndLetsThePersonTryAgainAtOnce() {
        val session = FakeSession()
        session.codeRequestAnswer = CodeRequestResult.Refused(SignInFailure.Unavailable)
        val viewModel = viewModelAtCode(session)
        var state = viewModel.state.value
        assertEquals(SignInFailure.Unavailable, state.formFailure)
        assertEquals(0, state.resendIn)
        session.codeRequestAnswer = CodeRequestResult.Sent(6)
        viewModel.onSendCode()
        state = viewModel.state.value
        assertNull(state.failure)
        assertTrue(state.resent)
        assertEquals(2, session.requests.size)
    }

    @Test fun cloudsCodeLengthSetsHowManyDigitsAreKept() {
        val session = FakeSession()
        session.codeRequestAnswer = CodeRequestResult.Sent(8)
        val viewModel = viewModelAtCode(session)
        viewModel.onCodeChange("123456")
        assertTrue(session.codeCalls.isEmpty())
        viewModel.onCodeChange("12345678")
        assertEquals(listOf("owner@shop.co.ke" to "12345678"), session.codeCalls)
    }

    @Test fun usePasswordGoesBackKeepingTheEmailAndForgettingTheCode() {
        val session = FakeSession { it.value = SessionState.Failed(SignInFailure.WrongDetails) }
        val viewModel = viewModelAtCode(session)
        viewModel.onCodeChange("482915")
        viewModel.onUsePassword()
        val state = viewModel.state.value
        assertEquals(SignInStep.Password, state.step)
        assertEquals("owner@shop.co.ke", state.email)
        assertEquals("", state.code)
        assertNull(state.failure)
        assertEquals(0, state.resendIn)
    }

    private val scope = Scope("i", "https://engine.example", "shop", "owner")
    private val user = SessionUser("owner", "owner@shop.co.ke", "Owner")
}
