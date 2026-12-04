package com.kora.mobile.feature.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the sign-in screen needs from the session: its state and one way to start signing in. */
interface SigningIn {
    val state: StateFlow<SessionState>

    suspend fun signIn(
        email: String,
        password: String,
    )
}

/** Holds what is typed and turns the session's answer into [SignInUiState]. Typed text survives a failure. */
class SignInViewModel(
    private val session: SigningIn,
) : ViewModel() {
    private val form = MutableStateFlow(Form())

    val state: StateFlow<SignInUiState> =
        combine(form, session.state) { form, sessionState -> form.toUiState(sessionState) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, SignInUiState())

    init {
        // Once signed in, the password is forgotten; after a sign-out the person comes back with the email kept.
        viewModelScope.launch {
            session.state.collect { sessionState ->
                if (sessionState is SessionState.SignedIn) form.update { it.copy(password = "", attempted = false) }
            }
        }
    }

    fun onEmailChange(email: String) = form.update { it.copy(email = email, fieldError = null) }

    fun onPasswordChange(password: String) = form.update { it.copy(password = password, fieldError = null) }

    fun onTogglePassword() = form.update { it.copy(passwordShown = !it.passwordShown) }

    /** Back to the email step, keeping the email, dropping the password and any earlier answer. */
    fun onChangeEmail() = form.update { Form(email = it.email, attempt = it.attempt) }

    /** The main button of the current step. */
    fun onContinue() {
        when (form.value.step) {
            SignInStep.Email -> continueWithEmail()
            SignInStep.Password -> signIn()
        }
    }

    private fun continueWithEmail() =
        form.update {
            val error = emailError(it.email)
            if (error == null) {
                it.copy(
                    step = SignInStep.Password,
                    email = it.email.trim(),
                    fieldError = null,
                    attempt = it.attempt + 1,
                )
            } else {
                it.copy(fieldError = error, attempt = it.attempt + 1)
            }
        }

    private fun signIn() {
        val current = form.value
        if (state.value.busy) return
        if (current.password.isEmpty()) {
            form.update { it.copy(fieldError = SignInFieldError.PasswordEmpty, attempt = it.attempt + 1) }
            return
        }
        form.update { it.copy(fieldError = null, attempted = true, attempt = it.attempt + 1) }
        viewModelScope.launch { session.signIn(current.email, current.password) }
    }

    private fun emailError(email: String): SignInFieldError? =
        when {
            email.isBlank() -> SignInFieldError.EmailEmpty
            !EMAIL.matches(email.trim()) -> SignInFieldError.EmailInvalid
            else -> null
        }

    private data class Form(
        val step: SignInStep = SignInStep.Email,
        val email: String = "",
        val password: String = "",
        val passwordShown: Boolean = false,
        val fieldError: SignInFieldError? = null,
        val attempted: Boolean = false,
        val attempt: Int = 0,
    ) {
        /** The session's answer counts only after this screen asked, so an old failure is never shown first. */
        fun toUiState(session: SessionState): SignInUiState {
            val answer = session.takeIf { attempted }
            return SignInUiState(
                step = step,
                email = email,
                password = password,
                passwordShown = passwordShown,
                fieldError = fieldError,
                failure = (answer as? SessionState.Failed)?.reason,
                preparing = answer == SessionState.Preparing,
                busy = answer == SessionState.Opening,
                attempt = attempt,
            )
        }
    }

    private companion object {
        val EMAIL = Regex("""[^\s@]+@[^\s@]+\.[^\s@]+""")
    }
}
