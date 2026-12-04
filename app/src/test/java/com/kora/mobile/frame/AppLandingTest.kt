package com.kora.mobile.frame

import com.kora.mobile.data.SessionState
import com.kora.mobile.data.SessionUser
import com.kora.mobile.data.SignInFailure
import com.kora.mobile.domain.model.Scope
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLandingTest {
    private val signedIn =
        SessionState.SignedIn(Scope("i", "https://engine.example", "shop", "amina"), SessionUser("amina", "", ""))

    @Test
    fun landingFollowsTheSessionAndWhetherSomeoneWasSignedIn() {
        val cases =
            listOf(
                Triple("fresh install", SessionState.SignedOut to false, Landing.SignIn),
                Triple("signed in goes straight to the workspace", signedIn to false, Landing.Workspace),
                Triple("signed in after a sign-out", signedIn to true, Landing.Workspace),
                Triple("just signed out", SessionState.SignedOut to true, Landing.SignedOut),
                Triple("sign in again after a sign-out", SessionState.SignedOut to false, Landing.SignIn),
                Triple("opening keeps the sign-in screen", SessionState.Opening to true, Landing.SignIn),
                Triple("preparing", SessionState.Preparing to true, Landing.SignIn),
                Triple("failed", SessionState.Failed(SignInFailure.Offline) to true, Landing.SignIn),
            )
        for ((name, input, expected) in cases) {
            assertEquals(name, expected, landingOf(input.first, input.second))
        }
    }
}
