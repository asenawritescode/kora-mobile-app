package com.kora.mobile.feature.signin

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.components.ZanaTextField
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.design.theme.tabular

@Composable
internal fun EmailChip(
    email: String,
    onChange: () -> Unit,
    enabled: Boolean,
) {
    val colors = ZanaTheme.colors
    val shape = RoundedCornerShape(ZanaRadius.pill)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.paper, shape)
                .border(1.dp, colors.line, shape)
                .padding(start = ZanaSpace.l),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        Text(
            text = email,
            modifier = Modifier.weight(1f),
            style = ZanaTheme.type.bodyStrong,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        ZanaButton(
            label = stringResource(R.string.signin_change_email),
            onClick = onChange,
            variant = ZanaButtonVariant.Quiet,
            enabled = enabled,
        )
    }
}

@Composable
internal fun EmailField(
    state: SignInUiState,
    actions: SignInActions,
    focus: FocusRequester,
) {
    ZanaTextField(
        value = state.email,
        onValueChange = actions.onEmailChange,
        label = stringResource(R.string.signin_email_label),
        modifier = Modifier.focusRequester(focus),
        error = state.fieldError?.let { stringResource(it.words()) },
        readOnly = state.busy,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { actions.onContinue() }),
    )
}

@Composable
internal fun PasswordField(
    state: SignInUiState,
    actions: SignInActions,
    focus: FocusRequester,
) {
    val shown = state.passwordShown
    ZanaTextField(
        value = state.password,
        onValueChange = actions.onPasswordChange,
        label = stringResource(R.string.signin_password_label),
        modifier = Modifier.focusRequester(focus),
        error = state.fieldError?.let { stringResource(it.words()) },
        readOnly = state.busy,
        trailingIcon = {
            ZanaIconButton(
                icon = if (shown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription =
                    stringResource(if (shown) R.string.signin_hide_password else R.string.signin_show_password),
                onClick = actions.onTogglePassword,
            )
        },
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { actions.onContinue() }),
    )
}

/** The emailed code: digits only, so a paste with spaces works; sends itself once all digits are in. */
@Composable
internal fun CodeField(
    state: SignInUiState,
    actions: SignInActions,
    focus: FocusRequester,
) {
    val error =
        when {
            state.codeRefused -> stringResource(R.string.signin_error_code_wrong)
            state.fieldError == SignInFieldError.CodeIncomplete ->
                stringResource(R.string.signin_error_code_incomplete, state.codeLength)
            else -> state.fieldError?.let { stringResource(it.words()) }
        }
    ZanaTextField(
        value = state.code,
        onValueChange = actions.onCodeChange,
        label = stringResource(R.string.signin_code_label),
        modifier = Modifier.focusRequester(focus),
        error = error,
        readOnly = state.busy,
        textStyle = ZanaTheme.type.codeInput.tabular(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { actions.onContinue() }),
    )
}

@StringRes
private fun SignInFieldError.words(): Int =
    when (this) {
        SignInFieldError.EmailEmpty -> R.string.signin_error_email_empty
        SignInFieldError.EmailInvalid -> R.string.signin_error_email_invalid
        SignInFieldError.PasswordEmpty -> R.string.signin_error_password_empty
        SignInFieldError.CodeEmpty -> R.string.signin_error_code_empty
        SignInFieldError.CodeIncomplete -> R.string.signin_error_code_incomplete
    }

/** Under the password button: the emailed code as the other way in, then the password reset. */
@Composable
internal fun PasswordAlternatives(
    state: SignInUiState,
    actions: SignInActions,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ZanaSpace.l)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ZanaSpace.m)) {
            HorizontalDivider(Modifier.weight(1f), color = ZanaTheme.colors.line)
            Text(
                text = stringResource(R.string.signin_or),
                style = ZanaTheme.type.small,
                color = ZanaTheme.colors.ink3,
            )
            HorizontalDivider(Modifier.weight(1f), color = ZanaTheme.colors.line)
        }
        ZanaButton(
            label = stringResource(R.string.signin_email_code),
            onClick = actions.onSendCode,
            variant = ZanaButtonVariant.Secondary,
            fullWidth = true,
            enabled = !state.busy,
        )
        ZanaButton(
            label = stringResource(R.string.signin_forgot_password),
            onClick = actions.onForgotPassword,
            modifier = Modifier.align(Alignment.CenterHorizontally),
            variant = ZanaButtonVariant.Quiet,
        )
    }
}

/** Under the code button: ask for a new code (after a short wait), or go back to the password. */
@Composable
internal fun CodeAlternatives(
    state: SignInUiState,
    actions: SignInActions,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        ZanaButton(
            label =
                if (state.resendIn > 0) {
                    stringResource(R.string.signin_resend_wait, state.resendIn)
                } else {
                    stringResource(R.string.signin_resend)
                },
            onClick = actions.onSendCode,
            variant = ZanaButtonVariant.Quiet,
            enabled = state.resendIn == 0 && !state.busy,
        )
        ZanaButton(
            label = stringResource(R.string.signin_use_password),
            onClick = actions.onUsePassword,
            variant = ZanaButtonVariant.Quiet,
            enabled = !state.busy,
        )
        if (state.resent) {
            Text(
                text = stringResource(R.string.signin_resent),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = ZanaTheme.type.small,
                color = ZanaTheme.colors.successInk,
                textAlign = TextAlign.Center,
            )
        }
    }
}
