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
import androidx.compose.material.icons.outlined.Lock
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
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/**
 * The page a signed-in person sees for a page their role does not open: says why, who to ask, and one way out.
 * The page name, the person and the way-out label come from the caller, so no module name lives here.
 */
@Composable
fun NoAccessPage(
    pageName: String,
    signedInAs: String,
    wayOutLabel: String,
    onWayOut: () -> Unit,
    modifier: Modifier = Modifier,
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
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = colors.amberInk,
            )
        }
        Text(
            text = stringResource(R.string.problem_no_access_title, pageName),
            style = type.pageTitle,
            color = colors.ink,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.problem_no_access_text, signedInAs),
            style = type.body,
            color = colors.ink2,
            textAlign = TextAlign.Center,
        )
        ZanaButton(label = wayOutLabel, onClick = onWayOut)
    }
}

private val ICON_TILE = 48.dp
