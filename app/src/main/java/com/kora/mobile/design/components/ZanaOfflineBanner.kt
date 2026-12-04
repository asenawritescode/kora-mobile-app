// The file is named for the composable it holds; the state enum is its only other type.
@file:Suppress("MatchingDeclarationName")

package com.kora.mobile.design.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.kora.mobile.design.theme.ZanaMotion
import kotlinx.coroutines.delay

/** Connection state the app-wide banner shows. [Online] shows nothing. */
enum class ZanaConnection {
    Online,
    Offline,
    BackOnline,
}

/** How long the "Back online" confirmation stays before it fades out. */
const val ZANA_BACK_ONLINE_MILLIS = 3_200L

/**
 * Thin banner under the top app bar while the phone is offline (amber), and a short confirmation when the
 * connection returns (green) that fades after [ZANA_BACK_ONLINE_MILLIS]. Built on [ZanaAlert].
 *
 * The caller supplies every sentence; this component holds no strings. [onTryNow] runs the "Try now" button.
 */
@Composable
fun ZanaOfflineBanner(
    connection: ZanaConnection,
    offlineTitle: String,
    offlineMessage: String,
    backOnlineTitle: String,
    backOnlineMessage: String,
    tryNowLabel: String,
    modifier: Modifier = Modifier,
    onTryNow: () -> Unit = {},
) {
    var confirmed by remember(connection) { mutableStateOf(true) }
    LaunchedEffect(connection) {
        if (connection == ZanaConnection.BackOnline) {
            delay(ZANA_BACK_ONLINE_MILLIS)
            confirmed = false
        }
    }
    AnimatedVisibility(
        visible = connection == ZanaConnection.Offline || (connection == ZanaConnection.BackOnline && confirmed),
        modifier = modifier,
        exit = fadeOut(animationSpec = tween(durationMillis = ZanaMotion.PANEL_MILLIS)),
    ) {
        if (connection == ZanaConnection.Offline) {
            ZanaAlert(
                title = offlineTitle,
                message = offlineMessage,
                tone = ZanaAlertTone.Warning,
                icon = Icons.Outlined.WifiOff,
                action = { ZanaButton(tryNowLabel, onClick = onTryNow, variant = ZanaButtonVariant.Secondary) },
            )
        } else {
            ZanaAlert(
                title = backOnlineTitle,
                message = backOnlineMessage,
                tone = ZanaAlertTone.Success,
                icon = Icons.Outlined.WifiOff,
            )
        }
    }
}
