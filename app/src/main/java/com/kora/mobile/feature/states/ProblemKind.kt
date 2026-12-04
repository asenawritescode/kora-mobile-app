package com.kora.mobile.feature.states

/**
 * The problem pages the app can show. [routeValue] is the `kind` string of the `Problem` route, so the route
 * stays a plain string and an unknown value is answered by the caller, never by a crash.
 */
enum class ProblemKind(
    val routeValue: String,
) {
    NoAccess("no-access"),
    LoadError("load-error"),
    ;

    companion object {
        /** The kind for a route value, or null when the route names no known problem page. */
        fun fromRoute(value: String): ProblemKind? = entries.firstOrNull { it.routeValue == value }
    }
}
