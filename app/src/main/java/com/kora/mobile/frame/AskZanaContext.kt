package com.kora.mobile.frame

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import com.kora.mobile.data.AskContext
import com.kora.mobile.navigation.HOME_ROUTE
import com.kora.mobile.navigation.Page
import com.kora.mobile.navigation.Record
import com.kora.mobile.navigation.RecordForm
import com.kora.mobile.navigation.Till

/**
 * The page Ask Zana is opened from, as Studio sends it: the workspace route, and on a record its type and name. A
 * record form that creates has no name yet, so it is the type's page.
 */
internal fun askContextOf(destination: Any?): AskContext =
    when (destination) {
        is Page -> AskContext(destination.route)
        is Till -> AskContext(destination.route)
        is Record -> recordContext(destination.type, destination.name)
        is RecordForm ->
            destination.name?.let { recordContext(destination.type, it) }
                ?: AskContext("$HOME_ROUTE/${destination.type}", destination.type)
        else -> AskContext(HOME_ROUTE)
    }

private fun recordContext(
    type: String,
    name: String,
) = AskContext("$HOME_ROUTE/$type/$name", type, name)

/** [askContextOf] for the destination a back stack entry shows. */
internal fun NavBackStackEntry?.askContext(): AskContext =
    when {
        this == null -> askContextOf(null)
        destination.hasRoute<Page>() -> askContextOf(toRoute<Page>())
        destination.hasRoute<Till>() -> askContextOf(toRoute<Till>())
        destination.hasRoute<Record>() -> askContextOf(toRoute<Record>())
        destination.hasRoute<RecordForm>() -> askContextOf(toRoute<RecordForm>())
        else -> askContextOf(null)
    }
