// Zana lock cover: a full-screen cover over the page the person was on while the app is locked after being idle.
// There is no board for it; it follows the signed-out page and the session-ended cover (DS-Native). It takes focus
// and swallows taps, so nothing underneath can be pressed. Unlock asks Android again; Sign out is always offered,
// so a failed or cancelled unlock never traps the person. All text is passed in.
package com.kora.mobile.security

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/** The lock cover. [title] is also the pane title TalkBack announces. */
@Composable
fun LockCover(
    title: String,
    text: String,
    unlockLabel: String,
    signOutLabel: String,
    onUnlock: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZanaTheme.colors
    val type = ZanaTheme.type
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.surface)
                .padding(ZanaSpace.l)
                .focusRequester(focus)
                .focusable()
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics { paneTitle = title },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = ZanaSize.textColumn),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = colors.ink3,
                modifier = Modifier.size(ZanaSize.statusIcon),
            )
            Text(text = title, style = type.pageTitle, color = colors.ink, textAlign = TextAlign.Center)
            Text(text = text, style = type.compact, color = colors.ink2, textAlign = TextAlign.Center)
            ZanaButton(label = unlockLabel, onClick = onUnlock, fullWidth = true)
            ZanaButton(
                label = signOutLabel,
                onClick = onSignOut,
                variant = ZanaButtonVariant.Quiet,
                fullWidth = true,
            )
        }
    }
}
