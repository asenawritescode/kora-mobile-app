package com.kora.mobile.feature.askzana

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.data.AskContext
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.di.factoryOf
import com.kora.mobile.domain.model.Scope

/**
 * The Ask Zana sheet for [context] in [scope]. The conversation lives in a view model keyed by workspace and page,
 * so a turn still waiting when the sheet closes finishes and shows when it opens again.
 */
@Composable
fun AskZanaRoute(
    scope: Scope,
    context: AskContext,
    onClose: () -> Unit,
) {
    val container = LocalAppContainer.current
    val viewModel: AskZanaViewModel =
        viewModel(
            key = "ask-zana|${scope.key}|${context.pathname}",
            factory = factoryOf { AskZanaViewModel(container.askZana, scope, context) },
        )
    LaunchedEffect(viewModel) { viewModel.onOpen() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel, onClose) {
            AskZanaActions(
                onDraft = viewModel::onDraft,
                onSend = viewModel::onSend,
                onApprove = viewModel::onApprove,
                onCancel = viewModel::onCancel,
                onRetry = viewModel::onOpen,
                onClose = onClose,
            )
        }
    AskZanaSheet(state, actions)
}
