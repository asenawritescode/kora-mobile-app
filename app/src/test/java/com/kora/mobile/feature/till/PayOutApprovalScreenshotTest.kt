package com.kora.mobile.feature.till

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.LocalStaticSpinner
import com.kora.mobile.design.components.SCRIM_ALPHA
import com.kora.mobile.design.components.ZanaSheetAction
import com.kora.mobile.design.components.ZanaSheetPanel
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.till.Direction
import com.kora.mobile.frame.ZanaTopBar
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The pay-out approval screens, light and dark. No board draws them: they are made of Zana's button, badge, alert and
 * sheet on the till's card style (WS-Till `pay-out`, `held-list`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class PayOutApprovalScreenshotTest {
    private val cashActions = CashMovementActions({}, {}, {}, {}, {}, {})
    private val actions = PayOutApprovalsActions()
    private val currency = TillFixtures.currency

    private val form =
        CashMovementUiState(
            currency = currency,
            directions = listOf(Direction.Out, Direction.In),
            direction = Direction.Out,
            reasons = listOf("Stock purchase", "Transport", "Wages", "Owner took cash", "Other"),
            takesNote = true,
            reason = "Transport",
            amount = "1500",
            note = "Boda to collect stock",
            tracksRequests = true,
        )

    private val emptyForm = form.copy(amount = "", reason = null, note = "")

    private fun request(
        status: RequestStatus,
        decidedBy: String? = null,
        decisionNote: String? = null,
    ) = PayOutRequest("CMOV-1", Money(1500), "Transport", "Boda to collect stock", status, decidedBy, decisionNote)

    @Test fun askForApproval() =
        record("till__pay-out-ask") {
            CashPage(
                form.copy(
                    problem = CashProblem.Refused("Over the limit. Ask for approval."),
                    canAsk = true,
                ),
            )
        }

    @Test fun requestWaiting() =
        record("till__pay-out-request-waiting") {
            CashPage(emptyForm.copy(requests = listOf(request(RequestStatus.Waiting))))
        }

    @Test fun requestApproved() =
        record("till__pay-out-request-approved") {
            CashPage(emptyForm.copy(requests = listOf(request(RequestStatus.Approved, "Amina W."))))
        }

    @Test fun requestDeclined() =
        record("till__pay-out-request-declined") {
            CashPage(
                emptyForm.copy(
                    requests = listOf(request(RequestStatus.Declined, "Amina W.", "Not today, ask me tomorrow")),
                ),
            )
        }

    private val waiting =
        listOf(
            WaitingPayOut("CMOV-1", Money(1500), "Transport", "Boda to collect stock", "Joseph K.", "Counter 1", 8),
            WaitingPayOut("CMOV-2", Money(12000), "Stock purchase", null, "Wanjiru M.", "Counter 2", 0),
        )

    private val list = PayOutApprovalsUiState(currency, loading = false, requests = waiting, canDecline = true)

    @Test fun approvalsList() = record("approvals__list") { Page(list) }

    @Test fun approvalsBusy() = record("approvals__approving") { Page(list.copy(deciding = "CMOV-1")) }

    @Test fun approvalsEmpty() = record("approvals__empty") { Page(list.copy(requests = emptyList())) }

    @Test fun approvalsOffline() =
        record("approvals__offline") {
            Page(list.copy(problem = CashProblem.NeedsConnection, loadProblem = ApprovalsLoadProblem.NeedsConnection))
        }

    @Test fun declineSheet() =
        record("approvals__decline-sheet") {
            val state = list.copy(declining = waiting.first(), note = "Not today, ask me tomorrow")
            Box(Modifier.fillMaxSize()) {
                Page(list)
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA)))
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = ZanaRadius.sheet, topEnd = ZanaRadius.sheet))
                        .background(ZanaTheme.colors.paper),
                ) {
                    ZanaSheetPanel(
                        title = "Decline pay-out of KES 1,500",
                        closeLabel = "Close",
                        onClose = {},
                        action = ZanaSheetAction("Decline pay-out", {}),
                    ) { DeclineBody(state, actions) }
                }
            }
        }

    @Composable
    private fun CashPage(state: CashMovementUiState) =
        Column(Modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
            TillHeader(connection = TillConnection.Online, onBack = {})
            CashMovement(state, cashActions, Modifier.weight(1f))
        }

    @Composable
    private fun Page(state: PayOutApprovalsUiState) =
        Column(Modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
            ZanaTopBar(title = "Pay-out approvals", onBack = {})
            PayOutApprovals(state, actions, Modifier.weight(1f))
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
