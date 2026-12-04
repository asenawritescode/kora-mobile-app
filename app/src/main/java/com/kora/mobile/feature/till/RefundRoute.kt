package com.kora.mobile.feature.till

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.di.AppContainer
import com.kora.mobile.di.factoryOf
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.Scope
import org.json.JSONObject

/**
 * The refund page for the open till [session], the entry point of the till menu. Offer it only when
 * [RefundContract.resolve] found the contract; [onBack] returns to the sale. A non-null [connection] (the
 * frame's state) decides the header chip, as for the till.
 */
@Composable
fun RefundRoute(
    container: AppContainer,
    scope: Scope,
    catalog: EngineApplicationCatalog,
    refund: RefundContract,
    session: JSONObject,
    currency: Currency,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    connection: TillConnection? = null,
) {
    val viewModel: RefundViewModel =
        viewModel(
            key = "refund|${scope.key}|${session.optString("name")}",
            factory =
                factoryOf {
                    val source = RepositoryRefundSource(container.till, scope, catalog, refund, session)
                    RefundViewModel(source, RefundParts(refund, currency, session))
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toasts = remember { ZanaSnackbarState() }
    val actions =
        remember(viewModel, onBack) {
            RefundActions(
                onReceiptChange = viewModel::onReceiptChange,
                onFind = viewModel::onFind,
                onToggleLine = viewModel::onToggleLine,
                onReason = viewModel::onReason,
                onToggleRestock = viewModel::onToggleRestock,
                onRefund = viewModel::onRefund,
                onMessageShown = viewModel::onMessageShown,
                onBack = onBack,
            )
        }
    RefundScreen(connection?.let { state.copy(connection = it) } ?: state, actions, toasts, modifier)
}
