package com.kora.mobile.feature.signin

import com.kora.mobile.data.SignInFailure

/** Where the person is in signing in: email, then a password or the code emailed to them. */
enum class SignInStep { Email, Password, Code }

/** What is wrong with the text typed in the current step's field. The screen words it. */
enum class SignInFieldError { EmailEmpty, EmailInvalid, PasswordEmpty, CodeEmpty, CodeIncomplete }

/**
 * Everything the sign-in screen draws. [failure] is what the last attempt answered; [preparing] means the
 * workspace is still being set up. [attempt] counts presses of the step's main button so the screen can move
 * focus to the first wrong field each time.
 */
data class SignInUiState(
    val step: SignInStep = SignInStep.Email,
    val email: String = "",
    val password: String = "",
    val passwordShown: Boolean = false,
    val fieldError: SignInFieldError? = null,
    val failure: SignInFailure? = null,
    val preparing: Boolean = false,
    val busy: Boolean = false,
    val attempt: Int = 0,
    val code: String = "",
    val codeLength: Int = DEFAULT_CODE_LENGTH,
    /** Seconds before a new code may be asked for; 0 when it may be asked now. */
    val resendIn: Int = 0,
    /** A new code was just sent on request. */
    val resent: Boolean = false,
) {
    /** True after an attempt that could not reach Cloud; typed text is kept. */
    val offline: Boolean get() = failure == SignInFailure.Offline

    /** On the code step Cloud's refusal is a wrong or expired code, worded under the field, not in the alert. */
    val codeRefused: Boolean get() = step == SignInStep.Code && failure == SignInFailure.WrongDetails

    /** The failure that belongs in the form alert; being offline has its own notice. */
    val formFailure: SignInFailure? get() = failure.takeUnless { it == SignInFailure.Offline || codeRefused }

    companion object {
        const val DEFAULT_CODE_LENGTH = 6
    }
}

/** What the person can do on the sign-in screen. The route fills these from the view model and the browser. */
data class SignInActions(
    val onEmailChange: (String) -> Unit,
    val onPasswordChange: (String) -> Unit,
    val onTogglePassword: () -> Unit,
    val onContinue: () -> Unit,
    val onChangeEmail: () -> Unit,
    val onCodeChange: (String) -> Unit,
    val onSendCode: () -> Unit,
    val onUsePassword: () -> Unit,
    val onForgotPassword: () -> Unit,
    /** Null while the page it opens does not exist: the screen then leaves the link out. */
    val onCreateWorkspace: (() -> Unit)?,
    val onPrivacy: (() -> Unit)?,
    val onHelp: () -> Unit,
)

/**
 * Pages the sign-in screen opens in the browser. Cloud serves the password reset; the website serves the rest.
 * A null link is left off the screen. Checked 2026-12-04: the website returns 404 for /signup and /legal, so
 * [create] and [privacy] stay null until those pages exist (then set them to "$WEBSITE/signup" and "$WEBSITE/legal").
 * Cloud answers 200 for every path, so [reset] cannot be verified from the status code.
 */
data class SignInLinks(
    val reset: String,
    val create: String?,
    val privacy: String?,
    val help: String,
) {
    companion object {
        private const val WEBSITE = "https://kora.mradiafrica.com"

        fun of(cloudBaseUrl: String) =
            SignInLinks(
                reset = cloudBaseUrl.trimEnd('/') + "/reset",
                create = null,
                privacy = null,
                help = "$WEBSITE/contact",
            )
    }
}
