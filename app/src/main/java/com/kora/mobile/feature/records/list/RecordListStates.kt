package com.kora.mobile.feature.records.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaEmptyKind
import com.kora.mobile.design.components.ZanaEmptyState
import com.kora.mobile.design.components.zanaPlaceholder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace

// The list page's non-row bodies: loading skeletons, empty, no results and offline.

@Composable
internal fun LoadingRows(animated: Boolean) {
    val label = stringResource(R.string.records_list_loading)
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(ZanaSpace.l)
                .semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        repeat(LOADING_ROWS) { PlaceholderRow(animated) }
    }
}

@Composable
internal fun PlaceholderRow(animated: Boolean) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ROW_HEIGHT)
                .zanaPlaceholder(RoundedCornerShape(ZanaRadius.lg), animated),
    )
}

@Composable
internal fun EmptyList(
    canCreate: Boolean,
    actions: RecordListActions,
) {
    ZanaEmptyState(
        kind = ZanaEmptyKind.FirstUse,
        title = stringResource(R.string.records_list_empty_title),
        text = stringResource(R.string.records_list_empty_text),
        actionLabel =
            stringResource(
                if (canCreate) R.string.records_list_empty_new else R.string.records_list_empty_check_again,
            ),
        onAction = if (canCreate) actions.onNew else actions.onRetry,
        modifier = Modifier.padding(ZanaSpace.l),
    )
}

@Composable
internal fun NoResults(
    search: String,
    actions: RecordListActions,
) {
    ZanaEmptyState(
        kind = ZanaEmptyKind.NoResults,
        title = stringResource(R.string.records_list_none_title, search.trim()),
        text = stringResource(R.string.records_list_none_text),
        actionLabel = stringResource(R.string.records_list_clear_search),
        onAction = actions.onClearSearch,
        modifier = Modifier.padding(ZanaSpace.l),
    )
}

@Composable
internal fun OfflineList(actions: RecordListActions) {
    Column(modifier = Modifier.padding(ZanaSpace.l)) {
        ZanaAlert(
            title = stringResource(R.string.records_list_offline_title),
            message = stringResource(R.string.records_list_offline_text),
            tone = ZanaAlertTone.Warning,
            action = {
                ZanaButton(
                    label = stringResource(R.string.records_list_try_again),
                    onClick = actions.onRetry,
                    variant = ZanaButtonVariant.Secondary,
                )
            },
        )
    }
}

private const val LOADING_ROWS = 6
private val ROW_HEIGHT = 64.dp
