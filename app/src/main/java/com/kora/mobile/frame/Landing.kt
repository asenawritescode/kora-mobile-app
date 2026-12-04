package com.kora.mobile.frame

import com.kora.mobile.data.SessionState

/** What the app shows first, before any workspace page. */
enum class Landing {
    /** Sign in with a Zana account. */
    SignIn,

    /** Right after signing out: what stays on the phone, and one button to sign in again. */
    SignedOut,

    /** Signed in: the workspace frame, which opens on the person's first page with nothing in between. */
    Workspace,
}

/**
 * Picks the [Landing]. [wasSignedIn] is true once this run of the app had a signed-in person and they have not
 * asked to sign in again; a person who never signed in, or whose session ended, goes straight to [Landing.SignIn].
 */
fun landingOf(
    session: SessionState,
    wasSignedIn: Boolean,
): Landing =
    when {
        session is SessionState.SignedIn -> Landing.Workspace
        wasSignedIn && session == SessionState.SignedOut -> Landing.SignedOut
        else -> Landing.SignIn
    }
