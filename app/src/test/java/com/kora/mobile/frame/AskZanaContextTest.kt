package com.kora.mobile.frame

import com.kora.mobile.data.AskContext
import com.kora.mobile.navigation.Page
import com.kora.mobile.navigation.Record
import com.kora.mobile.navigation.RecordForm
import com.kora.mobile.navigation.Till
import com.kora.mobile.navigation.Today
import org.junit.Assert.assertEquals
import org.junit.Test

/** What Ask Zana sends as the page, as Studio does. */
class AskZanaContextTest {
    @Test fun eachDestinationSendsItsWorkspaceRouteAndOnARecordItsTypeAndName() {
        val cases =
            mapOf<Any?, AskContext>(
                Today to AskContext("/workspace"),
                null to AskContext("/workspace"),
                Page("/workspace/customers") to AskContext("/workspace/customers"),
                Till("/workspace/till") to AskContext("/workspace/till"),
                Record("customers", "CUST-0007") to AskContext("/workspace/customers/CUST-0007", "customers", "CUST-0007"),
                RecordForm("customers", "CUST-0007") to AskContext("/workspace/customers/CUST-0007", "customers", "CUST-0007"),
                RecordForm("customers") to AskContext("/workspace/customers", "customers"),
            )
        for ((destination, expected) in cases) assertEquals("$destination", expected, askContextOf(destination))
    }
}
