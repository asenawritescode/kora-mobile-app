package com.kora.mobile.feature.till

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.data.textOrNull
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.di.AppContainer
import com.kora.mobile.di.factoryOf
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.SaleInputs
import org.json.JSONObject
import java.time.Clock
import java.time.format.DateTimeFormatter

/** Where closing the till leaves to: back to the sale, to opening a till again, or out of the till. */
class CloseExits(
    val onCancel: () -> Unit,
    val onOpenTill: () -> Unit,
    val onLeave: () -> Unit,
)

/** The shift pages the till menu opens over the sale. */
enum class ShiftScreen { Close, Report }

/** The till session a shift page works on: who is signed in, the published contract and the open session row. */
internal class ShiftContext(
    val container: AppContainer,
    val scope: Scope,
    val ready: TillSetup.Ready,
    val session: JSONObject,
    val till: String,
    val cashier: String,
)

/** The shift page for [screen]; [exits] says where closing the till leaves to. */
@Composable
internal fun ShiftScreenRoute(
    screen: ShiftScreen,
    context: ShiftContext,
    connection: TillConnection,
    exits: CloseExits,
) {
    with(context) {
        when (screen) {
            ShiftScreen.Close -> CloseTillRoute(container, scope, ready, session, till, cashier, connection, exits)
            ShiftScreen.Report ->
                XReportRoute(container, scope, ready, session, till, cashier, connection, exits.onCancel)
        }
    }
}

private fun reportDesk(
    container: AppContainer,
    scope: Scope,
    ready: TillSetup.Ready,
    session: JSONObject,
): RepositoryClosing {
    val contract = ready.contract
    val inputs = SaleInputs(ready.catalog, contract.operations.recordSale, contract.saleContext)
    val held = RepositoryTillDesk(container.till, scope, ready.catalog, contract, session, inputs)
    return RepositoryClosing(container.till, scope, ready.catalog, contract, session, held)
}

/**
 * Closing the till for the open [session]: count, difference, Z report, closed. Only called when the Engine publishes
 * a close operation. [till] keys the view model so a new session starts a fresh count.
 */
@Composable
internal fun CloseTillRoute(
    container: AppContainer,
    scope: Scope,
    ready: TillSetup.Ready,
    session: JSONObject,
    till: String,
    cashier: String,
    connection: TillConnection,
    exits: CloseExits,
) {
    val close = ready.contract.operations.close ?: return
    val viewModel: CloseTillViewModel =
        viewModel(
            key = "close|${scope.key}|$till",
            factory =
                factoryOf {
                    val clock = Clock.systemDefaultZone()
                    val since =
                        session
                            .textOrNull("creation")
                            ?.let { localTime(it, clock) }
                            ?.format(DateTimeFormatter.ofPattern("HH:mm"))
                    val name = session.textOrNull("cashier_name") ?: cashier
                    val setup = CloseSetup(close, session, ready.currency, name, since)
                    CloseTillViewModel(reportDesk(container, scope, ready, session), setup, clock)
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel, exits) {
            CloseTillActions(
                onCount = viewModel::onCount,
                onNext = viewModel::onNext,
                onCancel = exits.onCancel,
                onRecount = viewModel::onRecount,
                onReason = viewModel::onReason,
                onNote = viewModel::onNote,
                onLeft = viewModel::onLeft,
                onHeld = viewModel::onHeld,
                onClose = viewModel::onClose,
                onReportDone = viewModel::onReportDone,
                onSeeReport = viewModel::onSeeReport,
                onOpenTill = exits.onOpenTill,
                onLeave = exits.onLeave,
            )
        }
    val back =
        when (state.step) {
            CloseStep.Count -> exits.onCancel
            CloseStep.Difference -> viewModel::onRecount
            CloseStep.Report -> viewModel::onReportDone
            CloseStep.Closed -> exits.onLeave
        }
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
        TillHeader(connection = connection, onBack = back)
        CloseTill(state, actions, Modifier.weight(1f))
    }
}

/** The X report for the open [session]: the shift's totals so far; the shift stays open. */
@Composable
internal fun XReportRoute(
    container: AppContainer,
    scope: Scope,
    ready: TillSetup.Ready,
    session: JSONObject,
    till: String,
    cashier: String,
    connection: TillConnection,
    onBack: () -> Unit,
) {
    val viewModel: XReportViewModel =
        viewModel(
            key = "xreport|${scope.key}|$till",
            factory =
                factoryOf {
                    val name = session.textOrNull("cashier_name") ?: cashier
                    XReportViewModel(reportDesk(container, scope, ready, session), ready.currency, name)
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.load() }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
        TillHeader(connection = connection, onBack = onBack)
        XReportPage(state, Modifier.weight(1f))
    }
}
