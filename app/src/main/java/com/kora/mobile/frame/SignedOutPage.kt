// Zana signed-out page: what the person sees when the session has ended and nothing else is shown.
// Board WS-App `signed-out`: a centred column on the page surface with a sign-out icon, a title, one
// paragraph saying what is kept, and one full-width "Sign in again" button. All text is passed in.
package com.kora.mobile.frame

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** The signed-out page. [onSignIn] opens the sign-in screen; nothing on the page is lost. */
@Composable
fun SignedOutPage(
    title: String,
    text: String,
    actionLabel: String,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    val type = ZanaTheme.type
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.surface)
                .padding(ZanaSpace.l),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = ZanaSize.textColumn),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Logout,
                contentDescription = null,
                tint = colors.ink3,
                modifier = Modifier.size(ZanaSize.statusIcon),
            )
            Text(
                text = title,
                style = type.pageTitle,
                color = colors.ink,
                textAlign = TextAlign.Center,
            )
            Text(
                text = text,
                style = type.compact,
                color = colors.ink2,
                textAlign = TextAlign.Center,
            )
            ZanaButton(
                label = actionLabel,
                onClick = onSignIn,
                fullWidth = true,
            )
        }
    }
}
