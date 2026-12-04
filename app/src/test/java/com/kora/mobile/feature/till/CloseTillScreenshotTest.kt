package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.LocalStaticSpinner
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Money
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** WS-Till `close-count`, `close-difference`, `z-report` and `till-closed` (and the X report), light and dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class CloseTillScreenshotTest {
    private val currency = TillFixtures.currency
    private val nothing = CloseTillActions({}, {}, {}, {}, {}, {}, {}, { _, _ -> }, {}, {}, {}, {}, {})

    private val count = CloseTillUiState(currency = currency, counted = "19520")

    private val cash =
        CashCheck(
            expected = Money(19720),
            counted = Money(19520),
            terms = expectedTerms(CloseFixtures.expected, currency),
        )

    private val difference =
        count.copy(
            step = CloseStep.Difference,
            since = "07:58",
            cashier = "Joseph K.",
            salesCount = 64,
            cash = cash,
            reasons = listOf("Wrong change given", "Pay-out not recorded", "Sale not rung up", "Don't know"),
            takesNote = true,
            takesLeft = true,
            reason = "Wrong change given",
        )

    private val report = buildReport(CloseFixtures.fullReport, currency, "Joseph K.", TillFixtures.clock)

    private val reportStep =
        difference.copy(
            step = CloseStep.Report,
            report = report,
            closed = ClosedInfo("Counter 1", "Joseph K.", "21:06", Money(2000)),
        )

    @Test fun closeCount() = record("till__close-count") { Page(count) }

    @Test fun closeCountError() =
        record("till__close-count-error") {
            Page(CloseTillUiState(currency, countError = true))
        }

    @Test fun closeDifference() = record("till__close-difference") { Page(difference) }

    @Test fun closeDifferenceMatchesWithHeldSales() =
        record("till__close-difference-held") {
            val held =
                listOf(
                    HeldChoice("SALE-1", "Mama Njeri", Money(450)),
                    HeldChoice("SALE-2", "Customer at the door", Money(900), void = true),
                )
            val matching = cash.copy(counted = Money(19720))
            Page(difference.copy(cash = matching, reason = null, held = held, left = "2000"))
        }

    @Test fun closeRefused() =
        record("till__close-refused") {
            val words = "A pay-out request is still waiting. Cancel it or wait for the answer."
            val refused = CloseProblem.Refused(words)
            Page(difference.copy(cash = cash.copy(counted = Money(19720)), reason = null, problem = refused))
        }

    @Test fun closeOffline() =
        record("till__close-offline") {
            Page(difference.copy(cash = cash.copy(counted = Money(19720)), problem = CloseProblem.NeedsConnection))
        }

    @Test fun zReport() = record("till__z-report") { Page(reportStep) }

    @Test fun zReportCashier() =
        record("till__z-report-cashier") {
            val rows = CloseFixtures.fullReport.copy(sales = null, payouts = null, methods = null, refunds = null)
            val cashier = buildReport(rows, currency, "Joseph K.", TillFixtures.clock)
            Page(reportStep.copy(report = cashier))
        }

    @Test fun tillClosed() = record("till__till-closed") { Page(reportStep.copy(step = CloseStep.Closed)) }

    @Test fun xReport() =
        record("till__x-report") {
            val rows = CloseFixtures.fullReport.copy(closed = null)
            val open = buildReport(rows, currency, "Joseph K.", TillFixtures.clock)
            Header { XReportPage(XReportState.Loaded(open), Modifier.weight(1f)) }
        }

    @Composable
    private fun Page(state: CloseTillUiState) = Header { CloseTill(state, nothing, Modifier.weight(1f)) }

    @Composable
    private fun Header(body: @Composable ColumnScope.() -> Unit) =
        Column(Modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
            TillHeader(connection = TillConnection.Online, onBack = {})
            body()
        }

    private fun record(
        name: String,
        content: @Composable () -> Unit,
    ) {
        captureLightAndDark(name) { CompositionLocalProvider(LocalStaticSpinner provides true) { content() } }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/${name}__${theme}__phone.png").length() > 0)
        }
    }
}
