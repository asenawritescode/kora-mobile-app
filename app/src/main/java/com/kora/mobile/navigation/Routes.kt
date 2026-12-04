package com.kora.mobile.navigation

import com.kora.mobile.data.SessionState
import com.kora.mobile.domain.StartPlace
import kotlinx.serialization.Serializable

/** The workspace home address: a page route that opens no record list. */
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

/** One record of type [type], by its [name]. Full screen: its own top bar with Up. */
@Serializable
data class Record(
    val type: String,
    val name: String,
)

/** The form that creates a record of [type], or edits the record [name] when it is set. Full screen. */
@Serializable
data class RecordForm(
    val type: String,
    val name: String? = null,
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

/** The pay-outs waiting for the owner's or a manager's answer. Offered only when the user's contract publishes it. */
@Serializable
data object PayOutApprovalsPage

/** The approvals waiting for this person: Studio's `/workspace/requests`, which is not a record type. */
@Serializable
data object ApprovalsPage

/** One request of the inbox, by its [id]. Full screen: its own top bar with Up. */
@Serializable
data class ApprovalRequestPage(
    val id: String,
)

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
 * Where the app opens. Anyone not signed in opens sign-in; a signed-in person opens the place [start] names
 * (H1's `startRoute`: the till for someone with a register, otherwise Today).
 */
fun startDestination(
    session: SessionState,
    start: StartPlace,
): Any =
    when (session) {
        is SessionState.SignedIn ->
            when (start) {
                is StartPlace.Till -> Till(start.route)
                StartPlace.Today -> Today
            }
        SessionState.SignedOut,
        SessionState.Opening,
        SessionState.Preparing,
        is SessionState.Failed,
        -> SignIn
    }
