package com.kora.mobile.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The pages the app frame draws for the destinations built in the frame package. Each is empty until the frame
 * (C10) supplies it, so the host stays testable without a frame.
 */
class FramePages(
    val page: @Composable (Page) -> Unit = { EmptyPage() },
    val menu: @Composable () -> Unit = { EmptyPage() },
    val profile: @Composable () -> Unit = { EmptyPage() },
    val notifications: @Composable () -> Unit = { EmptyPage() },
    val search: @Composable () -> Unit = { EmptyPage() },
    val problem: @Composable (Problem) -> Unit = { EmptyPage() },
)

/** A page with nothing on it yet. */
@Composable
internal fun EmptyPage() {
    Box(Modifier.fillMaxSize())
}
