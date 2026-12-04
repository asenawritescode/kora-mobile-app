package com.kora.mobile.navigation

import com.kora.mobile.data.SessionState
import com.kora.mobile.data.SessionUser
import com.kora.mobile.data.SignInFailure
import com.kora.mobile.domain.model.Scope
import org.junit.Assert.assertEquals
import org.junit.Test

class StartDestinationTest {
    private val signedIn =
        SessionState.SignedIn(Scope("i", "https://engine.example", "shop", "amina"), SessionUser("amina", "", ""))

    @Test
    fun startDestinationFollowsSessionState() {
        val cases =
            listOf(
                Triple("signed out", SessionState.SignedOut to null, SignIn),
                Triple("opening", SessionState.Opening to "/workspace/till", SignIn),
                Triple("preparing", SessionState.Preparing to null, SignIn),
                Triple("failed", SessionState.Failed(SignInFailure.Offline) to null, SignIn),
                Triple("signed in, no start page", signedIn to null, Page(HOME_ROUTE)),
                Triple("signed in, register first", signedIn to "/workspace/till", Till("/workspace/till")),
            )
        for ((name, input, expected) in cases) {
            assertEquals(name, expected, startDestination(input.first, input.second))
        }
    }
}
