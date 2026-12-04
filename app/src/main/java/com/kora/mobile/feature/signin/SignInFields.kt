package com.kora.mobile.feature.signin

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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

@StringRes
private fun SignInFieldError.words(): Int =
    when (this) {
        SignInFieldError.EmailEmpty -> R.string.signin_error_email_empty
        SignInFieldError.EmailInvalid -> R.string.signin_error_email_invalid
        SignInFieldError.PasswordEmpty -> R.string.signin_error_password_empty
    }
