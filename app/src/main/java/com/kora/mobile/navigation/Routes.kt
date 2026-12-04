package com.kora.mobile.navigation

import com.kora.mobile.data.SessionState
import kotlinx.serialization.Serializable

/** The workspace home address, used when the navigation names no start page. */
const val HOME_ROUTE = "/workspace"

/** Sign in with the Zana account. Full screen, no tabs. */
@Serializable
data object SignIn

/** The Today page: what needs attention now. Opens for everyone without a till. */
@Serializable
data object Today

/** A page of the workspace, addressed like Studio: `/workspace/<resource>`. */
@Serializable
data class Page(
    val route: String,
)

/** A register page (layout type `register`). Full screen, no tabs. */
@Serializable
data class Till(
    val route: String,
)

/** The full-screen Menu list. */
@Serializable
data object Menu

/** The signed-in person's profile and device preferences. */
@Serializable
data object Profile

/** The notifications list. */
@Serializable
data object Notifications

/** Search over the pages of the workspace. */
@Serializable
data object Search

/** The page shown after signing out. */
@Serializable
data object SignedOut

/** A problem page; [kind] names which one (offline, no access, not found...). */
@Serializable
data class Problem(
    val kind: String,
)

/**
 * Where the app opens. Anyone not signed in opens sign-in; a signed-in person opens the start page the navigation
 * gives ([startRoute], a register for a cashier) or the workspace home when it gives none.
 */
fun startDestination(
    session: SessionState,
    startRoute: String?,
): Any =
    when (session) {
        is SessionState.SignedIn -> startRoute?.let(::Till) ?: Page(HOME_ROUTE)
        SessionState.SignedOut,
        SessionState.Opening,
        SessionState.Preparing,
        is SessionState.Failed,
        -> SignIn
    }
