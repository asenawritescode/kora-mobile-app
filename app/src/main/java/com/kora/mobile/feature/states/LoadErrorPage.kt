package com.kora.mobile.feature.states

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/**
 * The page shown when a page fails to load: plain words, a short [code] to quote, and a retry. It never shows
 * the underlying error text or engine ids; the caller passes only the code. [onSignIn], when given, adds a way out
 * for a person the page cannot help: sign in again.
 */
@Composable
fun LoadErrorPage(
    code: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onSignIn: (() -> Unit)? = null,
) {
    val colors = ZanaTheme.colors
    val type = ZanaTheme.type
    Column(
        modifier = modifier.fillMaxWidth().padding(ZanaSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        Box(
            modifier =
                Modifier
                    .size(ICON_TILE)
                    .background(colors.surface2, RoundedCornerShape(ZanaRadius.lg)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Warning,
                contentDescription = null,
                tint = colors.red,
            )
        }
        Text(
            text = stringResource(R.string.problem_load_error_title),
            style = type.pageTitle,
            color = colors.ink,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.problem_load_error_text),
            style = type.body,
            color = colors.ink2,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.problem_load_error_code, code),
            style = type.mono,
            color = colors.ink3,
            textAlign = TextAlign.Center,
        )
        ZanaButton(
            label = stringResource(R.string.problem_retry),
            onClick = onRetry,
            variant = ZanaButtonVariant.Primary,
        )
        if (onSignIn != null) {
            ZanaButton(
                label = stringResource(R.string.sign_in_again),
                onClick = onSignIn,
                variant = ZanaButtonVariant.Secondary,
            )
        }
    }
}

private val ICON_TILE = 48.dp
