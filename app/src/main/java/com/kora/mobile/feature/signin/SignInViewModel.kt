package com.kora.mobile.feature.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.CodeRequestResult
import com.kora.mobile.data.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/** What the sign-in screen needs from the session: its state and the ways to start signing in. */
interface SigningIn {
    val state: StateFlow<SessionState>

    suspend fun signIn(
        email: String,
        password: String,
    )

    suspend fun requestCode(email: String): CodeRequestResult

    suspend fun signInWithCode(
        email: String,
        code: String,
    )
}

/** Holds what is typed and turns the session's answer into [SignInUiState]. Typed text survives a failure. */
class SignInViewModel(
    private val session: SigningIn,
) : ViewModel() {
    private val form = MutableStateFlow(Form())
    private val sender =
        CodeSender(viewModelScope, session::requestCode) { change ->
            form.update { it.copy(delivery = change(it.delivery)) }
        }

    val state: StateFlow<SignInUiState> =
        combine(form, session.state) { form, sessionState -> form.toUiState(sessionState) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, SignInUiState())

    init {
        // Once signed in, the password is forgotten; after a sign-out the person comes back with the email kept.
        viewModelScope.launch {
            session.state.collect { sessionState ->
                if (sessionState is SessionState.SignedIn) {
                    form.update { it.copy(password = "", code = "", attempted = false) }
                }
            }
        }
    }

    fun onEmailChange(email: String) = form.update { it.copy(email = email, fieldError = null) }

    fun onPasswordChange(password: String) = form.update { it.copy(password = password, fieldError = null) }

    fun onTogglePassword() = form.update { it.copy(passwordShown = !it.passwordShown) }

    /** Back to the email step, keeping the email, dropping the password, the code and any earlier answer. */
    fun onChangeEmail() {
        sender.stop()
        form.update { Form(email = it.email, attempt = it.attempt) }
    }

    /** Back from the code step to the password, keeping the email. */
    fun onUsePassword() {
        sender.stop()
        form.update { Form(step = SignInStep.Password, email = it.email, attempt = it.attempt + 1) }
    }

    /**
     * Digits only, so a pasted "482 913" works. The code is sent as soon as it is complete, but only when this
     * change made it complete, so a seventh digit typed on a full code does not send it twice.
     */
    fun onCodeChange(typed: String) {
        val current = form.value
        val code = typed.filter { it in '0'..'9' }.take(current.delivery.codeLength)
        form.update {
            it.copy(code = code, fieldError = null, attempted = false, delivery = it.delivery.copy(failure = null))
        }
        if (code.length == current.delivery.codeLength && code != current.code) verifyCode()
    }

    /**
     * From the password step: go to the code step and email a code. On the code step: ask for a new one, once
     * the wait after the last one is over.
     */
    fun onSendCode() {
        val current = form.value
        if (current.delivery.sending || current.delivery.waitSeconds > 0 || state.value.busy) return
        form.update {
            it.copy(
                step = SignInStep.Code,
                password = "",
                code = "",
                fieldError = null,
                attempted = false,
                attempt = it.attempt + 1,
            )
        }
        sender.send(current.email, again = current.step == SignInStep.Code)
    }

    /** The main button of the current step. */
    fun onContinue() {
        when (form.value.step) {
            SignInStep.Email -> form.update { it.afterEmail() }
            SignInStep.Password -> signIn()
            SignInStep.Code -> verifyCode()
        }
    }

    private fun verifyCode() {
        if (state.value.busy) return
        val checked = form.updateAndGet { it.afterCode() }
        if (checked.fieldError != null) return
        viewModelScope.launch { session.signInWithCode(checked.email, checked.code) }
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

    private data class Form(
        val step: SignInStep = SignInStep.Email,
        val email: String = "",
        val password: String = "",
        val passwordShown: Boolean = false,
        val fieldError: SignInFieldError? = null,
        val attempted: Boolean = false,
        val attempt: Int = 0,
        val code: String = "",
        val delivery: CodeDelivery = CodeDelivery(),
    ) {
        /** The email step's button: on to the password if the address looks right, else say what is wrong. */
        fun afterEmail(): Form {
            val error =
                when {
                    email.isBlank() -> SignInFieldError.EmailEmpty
                    !EMAIL.matches(email.trim()) -> SignInFieldError.EmailInvalid
                    else -> null
                }
            return if (error == null) {
                copy(step = SignInStep.Password, email = email.trim(), fieldError = null, attempt = attempt + 1)
            } else {
                copy(fieldError = error, attempt = attempt + 1)
            }
        }

        /** The code step's button: asks only when every digit is in, else says what is missing. */
        fun afterCode(): Form {
            val error =
                when {
                    code.isEmpty() -> SignInFieldError.CodeEmpty
                    code.length < delivery.codeLength -> SignInFieldError.CodeIncomplete
                    else -> null
                }
            return copy(
                fieldError = error,
                attempted = error == null,
                delivery = delivery.copy(failure = null),
                attempt = attempt + 1,
            )
        }

        /** The session's answer counts only after this screen asked, so an old failure is never shown first. */
        fun toUiState(session: SessionState): SignInUiState {
            val answer = session.takeIf { attempted }
            return SignInUiState(
                step = step,
                email = email,
                password = password,
                passwordShown = passwordShown,
                fieldError = fieldError,
                failure = delivery.failure ?: (answer as? SessionState.Failed)?.reason,
                preparing = answer == SessionState.Preparing,
                busy = answer == SessionState.Opening,
                attempt = attempt,
                code = code,
                codeLength = delivery.codeLength,
                resendIn = delivery.waitSeconds,
                resent = delivery.resent,
            )
        }
    }

    private companion object {
        val EMAIL = Regex("""[^\s@]+@[^\s@]+\.[^\s@]+""")
    }
}
