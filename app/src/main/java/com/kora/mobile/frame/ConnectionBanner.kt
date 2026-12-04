package com.kora.mobile.frame

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaConnection
import com.kora.mobile.design.components.ZanaOfflineBanner
import com.kora.mobile.feature.till.TillConnection
import java.util.Date

/**
 * The page area under the top bar: the connection banner above [content]. A page that draws its own top bar pads
 * for the status bar itself, so the banner takes that space while it is shown.
 */
@Composable
internal fun FrameBody(
    chrome: Chrome,
    connection: ConnectionState,
    onTryNow: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenWaiting: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val statusBar = WindowInsets.statusBars
    val own = chrome.topBar || chrome.ownTopBar
    val bannerOnBar = chrome.ownTopBar && connection.link != ZanaConnection.Online
    Column(modifier.then(if (own) Modifier else Modifier.windowInsetsPadding(statusBar))) {
        ConnectionBanner(
            connection = connection,
            onTryNow = onTryNow,
            onOpenWaiting = onOpenWaiting,
            modifier = if (bannerOnBar) Modifier.windowInsetsPadding(statusBar) else Modifier,
        )
        val consumed = if (bannerOnBar) Modifier.consumeWindowInsets(statusBar) else Modifier
        Box(Modifier.weight(1f).fillMaxWidth().then(consumed)) { content() }
    }
}

/** The till's chip says Offline exactly when the banner does; "back online" already counts as online. */
internal fun ConnectionState.till() =
    if (link == ZanaConnection.Offline) TillConnection.Offline else TillConnection.Online

/** The banner under the top bar while the phone cannot reach the Engine, and the short note when it can again. */
@Composable
private fun ConnectionBanner(
    connection: ConnectionState,
    onTryNow: () -> Unit,
    onOpenWaiting: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val synced = connection.lastSyncedAt?.let { DateFormat.getTimeFormat(context).format(Date(it)) }
    val saved = stringResource(R.string.connection_saved_here)
    val waiting = pluralStringResource(R.plurals.connection_waiting, connection.waiting, connection.waiting)
    val sentCount = connection.waitingOnReturn
    val sent =
        when {
            connection.waiting > 0 ->
                pluralStringResource(R.plurals.connection_sending, connection.waiting, connection.waiting)
            sentCount > 0 -> pluralStringResource(R.plurals.connection_sent, sentCount, sentCount)
            else -> stringResource(R.string.connection_up_to_date)
        }
    val offlineMessage =
        listOfNotNull(
            if (connection.waiting > 0) waiting else saved,
            synced?.let { stringResource(R.string.connection_last_synced, it) },
        ).joinToString(" ")
    ZanaOfflineBanner(
        connection = connection.link,
        offlineTitle = stringResource(R.string.connection_offline_title),
        offlineMessage = offlineMessage,
        backOnlineTitle = stringResource(R.string.connection_back_title),
        backOnlineMessage = sent,
        tryNowLabel = stringResource(R.string.connection_try_now),
        modifier = modifier.then(openList(connection, onOpenWaiting)),
        onTryNow = onTryNow,
    )
}

/** Tapping the offline banner opens the list of what is waiting, when something is. */
@Composable
private fun openList(
    connection: ConnectionState,
    onOpen: (() -> Unit)?,
): Modifier {
    if (onOpen == null || connection.link != ZanaConnection.Offline || connection.waiting == 0) return Modifier
    return Modifier.clickable(
        onClickLabel = stringResource(R.string.waiting_sales_open),
        role = Role.Button,
        onClick = onOpen,
    )
}
