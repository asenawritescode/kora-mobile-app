package com.kora.mobile.feature.signin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.kora.mobile.R
import com.kora.mobile.data.SignInFailure
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaMark
import com.kora.mobile.design.theme.ZanaLayout
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** Sign in with a Zana account: email, then password or an emailed code. Stateless; the route owns the state. */
@Composable
fun SignInScreen(
    state: SignInUiState,
    actions: SignInActions,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    Box(
        modifier
            .fillMaxSize()
            .background(colors.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .widthIn(max = ZanaLayout.formMaxWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ZanaSpace.xl, vertical = ZanaSpace.xl),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.l),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ZanaMark(size = ZanaSpace.xxl)
            if (state.offline) OfflineNotice()
            Heading(state)
            Form(state, actions)
            if (state.step == SignInStep.Email) actions.onCreateWorkspace?.let { CreateWorkspace(it) }
            Footer(actions)
        }
    }
}

@Composable
private fun OfflineNotice() {
    ZanaAlert(
        title = stringResource(R.string.signin_offline_title),
        message = stringResource(R.string.signin_offline_message),
        tone = ZanaAlertTone.Warning,
        icon = Icons.Outlined.WifiOff,
    )
}

@Composable
private fun Heading(state: SignInUiState) {
    val title =
        stringResource(if (state.step == SignInStep.Code) R.string.signin_code_title else R.string.signin_title)
    val subtitle =
        when (state.step) {
            SignInStep.Email -> stringResource(R.string.signin_subtitle_email)
            SignInStep.Password -> stringResource(R.string.signin_subtitle_password)
            SignInStep.Code -> stringResource(R.string.signin_subtitle_code, state.codeLength, state.email)
        }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.xs),
    ) {
        Text(
            text = title,
            style = ZanaTheme.type.pageTitle,
            color = ZanaTheme.colors.ink,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = ZanaTheme.type.body,
            color = ZanaTheme.colors.ink2,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Form(
    state: SignInUiState,
    actions: SignInActions,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) {
        Problem(state)
        if (state.step != SignInStep.Email) EmailChip(state.email, actions.onChangeEmail, !state.busy)
        key(state.step) {
            val focus = remember { FocusRequester() }
            when (state.step) {
                SignInStep.Email -> EmailField(state, actions, focus)
                SignInStep.Password -> PasswordField(state, actions, focus)
                SignInStep.Code -> CodeField(state, actions, focus)
            }
            // Move focus to the field after each press, so a wrong or new field is under the cursor first.
            LaunchedEffect(state.attempt) { if (state.attempt > 0) focus.requestFocus() }
        }
        MainAction(state, actions)
        when (state.step) {
            SignInStep.Email -> Unit
            SignInStep.Password -> PasswordAlternatives(state, actions)
            SignInStep.Code -> CodeAlternatives(state, actions)
        }
    }
}

@Composable
private fun Problem(state: SignInUiState) {
    val failure = state.formFailure
    when {
        state.preparing ->
            ZanaAlert(
                title = stringResource(R.string.signin_preparing_title),
                message = stringResource(R.string.signin_preparing_message),
                tone = ZanaAlertTone.Info,
            )
        failure != null -> {
            val words = failure.words()
            ZanaAlert(
                title = stringResource(words.first),
                message = stringResource(words.second),
                tone = ZanaAlertTone.Danger,
                announce = true,
            )
        }
    }
}

/** Title and next step of a failure. Offline is shown as the notice at the top, never here. */
private fun SignInFailure.words(): Pair<Int, Int> =
    when (this) {
        SignInFailure.WrongDetails -> R.string.signin_failure_wrong_title to R.string.signin_failure_wrong_message
        SignInFailure.NoWorkspace ->
            R.string.signin_failure_no_workspace_title to R.string.signin_failure_no_workspace_message
        SignInFailure.Unavailable ->
            R.string.signin_failure_unavailable_title to R.string.signin_failure_unavailable_message
        SignInFailure.Offline, SignInFailure.Unexpected ->
            R.string.signin_failure_unexpected_title to R.string.signin_failure_unexpected_message
    }

@Composable
private fun MainAction(
    state: SignInUiState,
    actions: SignInActions,
) {
    val label =
        stringResource(if (state.step == SignInStep.Email) R.string.signin_continue else R.string.signin_submit)
    ZanaButton(
        label = label,
        onClick = actions.onContinue,
        fullWidth = true,
        busy = state.busy,
        busyLabel = stringResource(R.string.signin_submitting),
    )
}

@Composable
private fun CreateWorkspace(onCreate: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.signin_no_workspace_prompt),
            style = ZanaTheme.type.body,
            color = ZanaTheme.colors.ink2,
        )
        ZanaButton(
            label = stringResource(R.string.signin_create_workspace),
            onClick = onCreate,
            variant = ZanaButtonVariant.Quiet,
        )
    }
}

@Composable
private fun Footer(actions: SignInActions) {
    Row(
        modifier = Modifier.padding(top = ZanaSpace.l),
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.onPrivacy?.let { onPrivacy ->
            ZanaButton(
                label = stringResource(R.string.signin_privacy),
                onClick = onPrivacy,
                variant = ZanaButtonVariant.Quiet,
            )
        }
        ZanaButton(
            label = stringResource(R.string.signin_help),
            onClick = actions.onHelp,
            variant = ZanaButtonVariant.Quiet,
        )
    }
}
