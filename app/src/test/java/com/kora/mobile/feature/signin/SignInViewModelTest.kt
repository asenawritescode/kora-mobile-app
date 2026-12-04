package com.kora.mobile.feature.signin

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

        override suspend fun signIn(
            email: String,
            password: String,
        ) {
            calls += email to password
            mutable.value = SessionState.Opening
            answer(mutable)
        }

        fun set(state: SessionState) {
            mutable.value = state
        }
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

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

    private val scope = Scope("i", "https://engine.example", "shop", "owner")
    private val user = SessionUser("owner", "owner@shop.co.ke", "Owner")
}
