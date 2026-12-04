package com.kora.mobile.feature.approvals

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kora.mobile.R
import com.kora.mobile.data.SessionState
import com.kora.mobile.data.requests.Answer
import com.kora.mobile.design.components.ZanaSnackbarHost
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.di.factoryOf
import com.kora.mobile.feature.till.newestNotice

@Composable
private fun answeredText(done: Answered): String =
    stringResource(
        if (done.answer == Answer.Approve) R.string.approvals_approved_toast else R.string.approvals_rejected_toast,
        done.title,
    )

/** The approvals waiting for this person. [onOpen] opens one request by its id. */
@Composable
fun ApprovalsRoute(
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = LocalAppContainer.current
    val session by container.session.state.collectAsStateWithLifecycle()
    val scope = (session as? SessionState.SignedIn)?.scope ?: return
    val viewModel: ApprovalsViewModel =
        viewModel(
            key = "approvals|${scope.key}",
            factory = factoryOf { ApprovalsViewModel(container.requests, scope) },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toasts = remember { ZanaSnackbarState() }
    val done = state.done?.let { answeredText(it) }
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
        remember(viewModel, onOpen) {
            ApprovalsActions(
                onApprove = viewModel::onApprove,
                onReject = viewModel::onReject,
                onNote = viewModel::onNote,
                onRejectConfirm = viewModel::onRejectConfirm,
                onRejectDismiss = viewModel::onRejectDismiss,
                onRefresh = viewModel::onRefresh,
                onOpen = onOpen,
            )
        }
    Box(modifier.fillMaxSize()) {
        Approvals(state, actions)
        ZanaSnackbarHost(toasts, Modifier.align(Alignment.BottomCenter))
    }
}

/** One request, by its [id]. */
@Composable
fun ApprovalDetailRoute(
    id: String,
    modifier: Modifier = Modifier,
) {
    val container = LocalAppContainer.current
    val session by container.session.state.collectAsStateWithLifecycle()
    val scope = (session as? SessionState.SignedIn)?.scope ?: return
    val viewModel: ApprovalDetailViewModel =
        viewModel(
            key = "approval|${scope.key}|$id",
            factory = factoryOf { ApprovalDetailViewModel(container.requests, scope, id) },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toasts = remember { ZanaSnackbarState() }
    val done = state.done?.let { answeredText(it) }
    LaunchedEffect(done) {
        if (done != null) {
            viewModel.onMessageShown()
            toasts.show(done)
        }
    }
    LaunchedEffect(viewModel) { viewModel.onRefresh() }
    val actions =
        remember(viewModel) {
            ApprovalsActions(
                onApprove = { viewModel.onApprove() },
                onReject = { viewModel.onReject() },
                onNote = viewModel::onNote,
                onRejectConfirm = viewModel::onRejectConfirm,
                onRejectDismiss = viewModel::onRejectDismiss,
                onRefresh = viewModel::onRefresh,
            )
        }
    Box(modifier.fillMaxSize()) {
        ApprovalDetail(state, actions)
        ZanaSnackbarHost(toasts, Modifier.align(Alignment.BottomCenter))
    }
}
