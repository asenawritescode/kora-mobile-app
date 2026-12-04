package com.kora.mobile.feature.records.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.data.SessionState
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.di.factoryOf
import com.kora.mobile.domain.Currency
import com.kora.mobile.feature.records.CurrencySupplier

/**
 * The list of record type [type] for the signed-in workspace. [repository] is the app's record repository (the
 * frame passes it); [title] is the page's own name from navigation, and the type's label when null. Draws nothing
 * while no one is signed in. The frame draws the top bar, so [showTopBar] is false there.
 */
@Composable
fun RecordListRoute(
    type: String,
    repository: RecordRepository,
    onOpen: (name: String) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    onBack: () -> Unit = {},
    showTopBar: Boolean = true,
) {
    val container = LocalAppContainer.current
    val session by container.session.state.collectAsStateWithLifecycle()
    val scope = (session as? SessionState.SignedIn)?.scope ?: return
    val viewModel: RecordListViewModel =
        viewModel(
            key = "${scope.key}|$type",
            factory =
                factoryOf {
                    val currency = CurrencySupplier { container.currency.currency(scope) ?: Currency.PLAIN }
                    RecordListViewModel(scope, type, repository, currency)
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saves by container.recordSaves.collectAsStateWithLifecycle()
    LaunchedEffect(saves) { viewModel.onRecordsChanged(saves) }
    val actions =
        remember(viewModel, onOpen, onNew, onBack) {
            RecordListActions(
                onOpen = onOpen,
                onNew = onNew,
                onSearch = viewModel::onSearch,
                onClearSearch = viewModel::clearSearch,
                onRetry = viewModel::retry,
                onRefresh = viewModel::refresh,
                onLoadMore = viewModel::loadMore,
                onBack = onBack,
            )
        }
    RecordListScreen(
        state = state,
        title = title ?: state.label,
        signedInAs = scope.userId,
        actions = actions,
        modifier = modifier,
        showTopBar = showTopBar,
    )
}
