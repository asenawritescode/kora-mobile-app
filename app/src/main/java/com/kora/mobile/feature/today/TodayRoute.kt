package com.kora.mobile.feature.today

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.data.SessionState
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.di.factoryOf

/**
 * Today destination: builds the view model for the signed-in workspace and hands it to [TodayScreen]. The frame
 * passes what each tap does; until it does, taps do nothing. Draws nothing while no one is signed in.
 */
@Composable
fun TodayRoute(
    modifier: Modifier = Modifier,
    onOpenPage: (route: String) -> Unit = {},
    onOpenRequest: (id: String) -> Unit = {},
    onOpenApp: (label: String) -> Unit = {},
    topBarActions: @Composable RowScope.() -> Unit = {},
) {
    val container = LocalAppContainer.current
    val session by container.session.state.collectAsStateWithLifecycle()
    val scope = (session as? SessionState.SignedIn)?.scope ?: return
    val viewModel: TodayViewModel =
        viewModel(
            key = scope.key,
            factory =
                factoryOf {
                    val sources = EngineTodaySources(container.navigation, container.attention, container.workspace)
                    TodayViewModel(scope, sources)
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel, onOpenPage, onOpenRequest, onOpenApp) {
            TodayActions(
                onOpenPage = { onOpenPage(it.route) },
                onOpenRequest = { onOpenRequest(it.id) },
                onOpenApp = { onOpenApp(it.label) },
                onRetryAttention = viewModel::retryAttention,
                onRetryPages = viewModel::retryNavigation,
                onRefresh = viewModel::refresh,
            )
        }
    TodayScreen(state = state, actions = actions, modifier = modifier, topBarActions = topBarActions)
}
