package com.kora.mobile.feature.till

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kora.mobile.R
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.feature.states.LoadErrorPage
import org.json.JSONObject

/**
 * Shows [content] for the open session, or only the open-till step when none is open. [onNotice] gets the
 * "Till open" message once, right after this gate opened the session.
 */
@Composable
fun SessionGate(
    viewModel: SessionGateViewModel,
    onLeave: () -> Unit,
    onNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (JSONObject) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions = OpenTillActions(viewModel::onCounter, viewModel::onAmount, viewModel::onOpen, onLeave)
    SessionGateContent(state, actions, viewModel::load, onNotice, modifier, content)
}

/** Stateless body of [SessionGate]. */
@Composable
fun SessionGateContent(
    state: SessionGateState,
    actions: OpenTillActions,
    onRetry: () -> Unit,
    onNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (JSONObject) -> Unit,
) {
    when (state) {
        SessionGateState.Checking ->
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.till_open_checking),
                    style = ZanaTheme.type.body,
                    color = ZanaTheme.colors.ink2,
                )
            }
        is SessionGateState.Open -> {
            val notice = state.openedFloat?.let { stringResource(R.string.till_open_done, it) }
            LaunchedEffect(notice) { notice?.let(onNotice) }
            content(state.session)
        }
        is SessionGateState.Opening -> OpenTill(state.form, actions, modifier)
        is SessionGateState.Problem -> GateProblemPage(state.kind, onRetry, modifier)
    }
}

@Composable
private fun GateProblemPage(
    kind: GateProblem,
    onRetry: () -> Unit,
    modifier: Modifier,
) {
    if (kind == GateProblem.CannotCheck) {
        LoadErrorPage(stringResource(R.string.till_open_check_code), onRetry, modifier)
        return
    }
    val text = if (kind == GateProblem.NoCounters) R.string.till_open_no_counters else R.string.till_open_not_set_up
    Box(modifier.fillMaxSize().padding(ZanaSpace.xl), contentAlignment = Alignment.Center) {
        Text(stringResource(text), style = ZanaTheme.type.body, color = ZanaTheme.colors.ink2)
    }
}
