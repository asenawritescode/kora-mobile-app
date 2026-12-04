package com.kora.mobile.feature.states

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProblemKindTest {
    @Test
    fun routeValuesMapToKinds() {
        val cases =
            listOf(
                "no-access" to ProblemKind.NoAccess,
                "load-error" to ProblemKind.LoadError,
                "NO-ACCESS" to null,
                "offline" to null,
                "" to null,
            )
        for ((route, expected) in cases) {
            assertEquals(route, expected, ProblemKind.fromRoute(route))
        }
    }

    @Test
    fun everyKindRoundTripsThroughItsRouteValue() {
        for (kind in ProblemKind.entries) {
            assertEquals(kind, ProblemKind.fromRoute(kind.routeValue))
        }
    }

    @Test
    fun unknownRouteValueIsNull() {
        assertNull(ProblemKind.fromRoute("not-a-page"))
    }
}
