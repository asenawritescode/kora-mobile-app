package com.kora.mobile.feature.till

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kora.mobile.data.QueueState
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.Scope

/** The saved changes of [scope] and what became of them, kept current while the page is on screen. */
@Composable
fun rememberQueueState(scope: Scope): State<QueueState> {
    val till = LocalAppContainer.current.till
    val flow = remember(scope.key) { till.queueState(scope) }
    return flow.collectAsStateWithLifecycle(QueueState(emptyList()))
}

/** The saved changes of [scope] as the waiting list sheet; [onDismiss] closes it. */
@Composable
fun WaitingSalesRoute(
    scope: Scope,
    onDismiss: () -> Unit,
) {
    val container = LocalAppContainer.current
    val queue by rememberQueueState(scope)
    var currency by remember { mutableStateOf(Currency.PLAIN) }
    LaunchedEffect(scope.key) { currency = container.currencySource.formatting(scope) }
    WaitingSalesSheet(waitingSales(queue, currency), onDismiss)
}
