// Zana session-ended cover: a full-screen cover over the page the person was on (DS-Native: "session
// ended: full-screen cover"). Board WS-States `all`. It takes focus when it appears and swallows taps, so
// nothing underneath can be pressed until the person signs in again. All text is passed in.
package com.kora.mobile.frame

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

/**
 * The session-ended cover. [kicker] is the short label ("Session ended") and is also the pane title
 * TalkBack announces; [onSignIn] opens the sign-in screen.
 */
@Composable
fun SessionEnded(
    kicker: String,
    title: String,
    text: String,
    actionLabel: String,
    onSignIn: () -> Unit,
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
                .semantics { paneTitle = kicker },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = ZanaSize.textColumn),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
        ) {
            Text(
                text = kicker,
                style = type.caption,
                color = colors.ink3,
                textAlign = TextAlign.Center,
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
