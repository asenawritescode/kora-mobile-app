package com.kora.mobile.feature.signin

import com.kora.mobile.data.SignInFailure

/**
 * Where the person is in signing in. The emailed-code step (D4) is a third value here and one more
 * branch in the screen; nothing else has to change.
 */
enum class SignInStep { Email, Password }

/** What is wrong with the text typed in the current step's field. The screen words it. */
enum class SignInFieldError { EmailEmpty, EmailInvalid, PasswordEmpty }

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
) {
    /** True after an attempt that could not reach Cloud; typed text is kept. */
    val offline: Boolean get() = failure == SignInFailure.Offline

    /** The failure that belongs in the form alert; being offline has its own notice. */
    val formFailure: SignInFailure? get() = failure.takeUnless { it == SignInFailure.Offline }
}

/** What the person can do on the sign-in screen. The route fills these from the view model and the browser. */
data class SignInActions(
    val onEmailChange: (String) -> Unit,
    val onPasswordChange: (String) -> Unit,
    val onTogglePassword: () -> Unit,
    val onContinue: () -> Unit,
    val onChangeEmail: () -> Unit,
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
