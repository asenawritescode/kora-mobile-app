package com.kora.mobile.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.frame.ZanaTopBar

/**
 * The pages the app frame draws for the destinations built in the frame package. Each is empty until the frame
 * (C10) supplies it, so the host stays testable without a frame. Today draws its own top bar, so it is given the
 * bar's action buttons to place in it.
 */
class FramePages(
    val today: @Composable (topBarActions: @Composable RowScope.() -> Unit) -> Unit = { actions ->
        ZanaTopBar(title = stringResource(R.string.today_title), actions = actions)
    },
    val till: @Composable (Till) -> Unit = { EmptyPage() },
    val page: @Composable (Page) -> Unit = { EmptyPage() },
    val record: @Composable (Record) -> Unit = { EmptyPage() },
    val recordForm: @Composable (RecordForm) -> Unit = { EmptyPage() },
    val menu: @Composable () -> Unit = { EmptyPage() },
    val profile: @Composable () -> Unit = { EmptyPage() },
    val notifications: @Composable () -> Unit = { EmptyPage() },
    val search: @Composable () -> Unit = { EmptyPage() },
    val approvals: @Composable () -> Unit = { EmptyPage() },
    val approvalRequest: @Composable (ApprovalRequestPage) -> Unit = { EmptyPage() },
    val payOutApprovals: @Composable () -> Unit = { EmptyPage() },
    val problem: @Composable (Problem) -> Unit = { EmptyPage() },
)

/** A page with nothing on it yet. */
@Composable
internal fun EmptyPage() {
    Box(Modifier.fillMaxSize())
}
