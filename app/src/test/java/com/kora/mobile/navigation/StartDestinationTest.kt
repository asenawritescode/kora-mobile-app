package com.kora.mobile.navigation

import com.kora.mobile.data.SessionState
import com.kora.mobile.data.SessionUser
import com.kora.mobile.data.SignInFailure
import com.kora.mobile.domain.StartPlace
import com.kora.mobile.domain.model.Scope
import org.junit.Assert.assertEquals
import org.junit.Test

class StartDestinationTest {
    private val signedIn =
        SessionState.SignedIn(Scope("i", "https://engine.example", "shop", "amina"), SessionUser("amina", "", ""))

    private val till = StartPlace.Till("/workspace/till")

    @Test
    fun startDestinationFollowsSessionState() {
        val cases =
            listOf(
                Triple("signed out", SessionState.SignedOut to StartPlace.Today, SignIn),
                Triple("opening", SessionState.Opening to StartPlace.Till("/workspace/till"), SignIn),
                Triple("preparing", SessionState.Preparing to StartPlace.Today, SignIn),
                Triple("failed", SessionState.Failed(SignInFailure.Offline) to StartPlace.Today, SignIn),
                Triple("signed in, no till", signedIn to StartPlace.Today, Today),
                Triple("signed in, with a till", signedIn to till, Till("/workspace/till")),
            )
        for ((name, input, expected) in cases) {
            assertEquals(name, expected, startDestination(input.first, input.second))
        }
    }
}
