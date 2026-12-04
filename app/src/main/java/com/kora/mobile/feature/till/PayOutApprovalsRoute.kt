package com.kora.mobile.feature.till

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.R
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.data.SessionState
import com.kora.mobile.design.components.ZanaSnackbarHost
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.di.AppContainer
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.di.factoryOf
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.OwnerApprovals
import kotlinx.coroutines.CancellationException

/** The pay-outs this user can answer: the contract and the money, or null when the Engine publishes no approving. */
private class OwnerPage(
    val catalog: EngineApplicationCatalog,
    val approvals: OwnerApprovals,
    val currency: Currency,
)

private suspend fun loadOwnerPage(
    container: AppContainer,
    scope: Scope,
): OwnerPage? =
    try {
        val catalog = container.workspace.publishedCatalog(scope)
        OwnerApprovals.resolve(catalog)?.let { OwnerPage(catalog, it, container.currencySource.formatting(scope)) }
    } catch (error: CancellationException) {
        throw error
    } catch (_: KoraError) {
        null
    }

/**
 * Whether the Menu offers the pay-out approvals page: true only when the user's published contract has the waiting
 * list and approve. False while it is still being read, so a signed-out or offline-first start shows no dead row.
 */
@Composable
fun rememberPayOutApprovalsOffered(): Boolean {
    val container = LocalAppContainer.current
    val session by container.session.state.collectAsStateWithLifecycle()
    val signedIn = session as? SessionState.SignedIn ?: return false
    var offered by remember { mutableStateOf(false) }
    LaunchedEffect(signedIn.scope.key) { offered = loadOwnerPage(container, signedIn.scope) != null }
    return offered
}

/** The page of pay-outs waiting for an answer. Draws nothing until the contract is read, and nothing if it has none. */
@Composable
fun PayOutApprovalsRoute(modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val session by container.session.state.collectAsStateWithLifecycle()
    val signedIn = session as? SessionState.SignedIn ?: return
    val scope = signedIn.scope
    var page by remember { mutableStateOf<OwnerPage?>(null) }
    LaunchedEffect(scope.key) { page = loadOwnerPage(container, scope) }
    val ready = page ?: return
    val viewModel: PayOutApprovalsViewModel =
        viewModel(
            key = "payout-approvals|${scope.key}",
            factory =
                factoryOf {
                    val approvals = ready.approvals
                    PayOutApprovalsViewModel(
                        RepositoryRequestsSource(container.till, scope, ready.catalog, approvals.waiting),
                        RepositoryCashDrawer(container.till, scope, ready.catalog),
                        OwnerParts(approvals.approve, approvals.decline, approvals.movementField),
                        ready.currency,
                    )
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toasts = remember { ZanaSnackbarState() }
    val done = state.done?.let { decisionText(it, ready.currency) }
    LaunchedEffect(done) {
        if (done != null) {
            viewModel.onMessageShown()
            toasts.show(done)
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.onRefresh()
        newestNotice(container.notifications, scope).collect(viewModel::onNotice)
    }
    val actions =
        remember(viewModel) {
            PayOutApprovalsActions(
                onApprove = viewModel::onApprove,
                onDecline = viewModel::onDecline,
                onNote = viewModel::onNote,
                onDeclineConfirm = viewModel::onDeclineConfirm,
                onDeclineDismiss = viewModel::onDeclineDismiss,
                onRefresh = viewModel::onRefresh,
                onMessageShown = viewModel::onMessageShown,
            )
        }
    Box(modifier.fillMaxSize()) {
        PayOutApprovals(state, actions)
        ZanaSnackbarHost(toasts, Modifier.align(Alignment.BottomCenter))
    }
}

/** The toast after the Engine took an answer. */
@Composable
internal fun decisionText(
    done: DecisionDone,
    currency: Currency,
): String =
    stringResource(
        if (done.approved) R.string.payout_approved_toast else R.string.payout_declined_toast,
        done.amount.format(currency),
    )
