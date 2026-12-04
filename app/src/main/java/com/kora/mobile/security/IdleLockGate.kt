package com.kora.mobile.security

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.kora.mobile.R

/**
 * Wraps the signed-in app. Past five idle minutes, [content] stays composed underneath (so the page and the sale in
 * progress are kept) and the lock cover goes over it. The prompt opens on its own while the app is on screen;
 * "Unlock" opens it again and "Sign out" leaves through [onSignOut]. Nothing here touches the offline queue.
 */
@Composable
fun IdleLockGate(
    lock: IdleLock,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val locked by lock.locked.collectAsStateWithLifecycle()
    TrackAppVisibility(lock)
    Box(
        modifier =
            modifier.pointerInput(lock) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        lock.onActivity()
                    }
                }
            },
    ) {
        content()
        if (locked) {
            UnlockCover(lock, onSignOut)
        }
    }
}

@Composable
private fun TrackAppVisibility(lock: IdleLock) {
    // The app is one activity, so its lifecycle is the app's: stop is "left the screen", start is "came back".
    // The check compares clock readings, so a rotation (stop then start at once) never locks.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lock, lifecycle) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> lock.onBackground()
                    Lifecycle.Event.ON_START -> lock.onForeground()
                    else -> Unit
                }
            }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun UnlockCover(
    lock: IdleLock,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.fragmentActivity() }
    val title = stringResource(R.string.lock_prompt_title)
    val subtitle = stringResource(R.string.lock_prompt_subtitle)
    var asking by remember { mutableStateOf(false) }
    val ask = {
        if (activity != null && !asking) {
            asking = true
            showUnlockPrompt(
                activity = activity,
                title = title,
                subtitle = subtitle,
                onUnlocked = {
                    asking = false
                    lock.unlock()
                },
                onNotUnlocked = { asking = false },
            )
        }
    }
    // The phone lock was removed while covered: nothing to prove with, so never block.
    LaunchedEffect(Unit) { if (!deviceCanUnlock(context)) lock.unlock() }
    // Ask each time the app is on screen and still covered, so coming back from another app asks again.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { ask() } }
    LockCover(
        title = stringResource(R.string.lock_title),
        text = stringResource(R.string.lock_text),
        unlockLabel = stringResource(R.string.lock_unlock),
        signOutLabel = stringResource(R.string.lock_sign_out),
        onUnlock = ask,
        onSignOut = onSignOut,
    )
}
