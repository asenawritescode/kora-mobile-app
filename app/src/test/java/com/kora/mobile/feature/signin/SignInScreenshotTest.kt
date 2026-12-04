package com.kora.mobile.feature.signin

import androidx.compose.runtime.CompositionLocalProvider
import com.kora.mobile.data.SignInFailure
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.LocalStaticSpinner
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class SignInScreenshotTest {
    private val actions =
        SignInActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})

    private val atPassword =
        SignInUiState(step = SignInStep.Password, email = "mama@dukaletu.co.ke", password = "mamanjeri")

    private fun record(
        name: String,
        state: SignInUiState,
    ) {
        captureLightAndDark("signin__$name") {
            CompositionLocalProvider(LocalStaticSpinner provides true) { SignInScreen(state, actions) }
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/signin__${name}__${theme}__phone.png").length() > 0)
        }
    }

    @Test fun email() = record("email", SignInUiState())

    @Test fun password() = record("password", atPassword.copy(password = ""))

    @Test fun error() = record("error", atPassword.copy(failure = SignInFailure.WrongDetails))

    @Test fun offline() = record("offline", atPassword.copy(failure = SignInFailure.Offline))

    @Test fun busy() = record("busy", atPassword.copy(busy = true))

    private val atCode =
        SignInUiState(step = SignInStep.Code, email = "mama@dukaletu.co.ke", resendIn = 0)

    @Test fun code() = record("code", atCode)

    @Test fun codeError() = record("code-error", atCode.copy(code = "482915", failure = SignInFailure.WrongDetails))

    @Test fun codeResent() = record("code-resent", atCode.copy(resent = true, resendIn = 30))

    @Test fun preparing() = record("preparing", atPassword.copy(preparing = true))
}
