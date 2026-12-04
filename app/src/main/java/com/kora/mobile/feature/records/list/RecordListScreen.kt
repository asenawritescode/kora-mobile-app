package com.kora.mobile.feature.records.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.components.ZanaRecordCard
import com.kora.mobile.design.components.ZanaTextField
import com.kora.mobile.design.components.zanaAnimationsEnabled
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.records.Shown
import com.kora.mobile.feature.states.LoadErrorPage
import com.kora.mobile.feature.states.NoAccessPage
import com.kora.mobile.frame.ZanaTopBar

/**
 * The list of one record type: top bar (unless the frame draws it: [showTopBar]), search box, then the body
 * [state] says (rows, or one of the loading,
 * empty, no-results, offline, no-access and failed pages). [signedInAs] is named on the no-access page.
 */
@Composable
fun RecordListScreen(
    state: RecordListUiState,
    title: String,
    signedInAs: String,
    actions: RecordListActions,
    modifier: Modifier = Modifier,
    animated: Boolean = zanaAnimationsEnabled(),
    showTopBar: Boolean = true,
) {
    Column(modifier = modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
        if (showTopBar) ZanaTopBar(title = title)
        if (state.hasSearchBox()) SearchBox(state, actions)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (state.body) {
                ListBody.Loading -> LoadingRows(animated)
                ListBody.Rows -> Rows(state, actions)
                ListBody.Empty -> EmptyList(state.canCreate, actions)
                ListBody.NoResults -> NoResults(state.search, actions)
                ListBody.Offline -> OfflineList(actions)
                ListBody.Refused ->
                    NoAccessPage(title, signedInAs, stringResource(R.string.records_list_go_back), actions.onBack)
                ListBody.Failed ->
                    LoadErrorPage(stringResource(R.string.records_list_load_error_code), actions.onRetry)
            }
        }
    }
}

private fun RecordListUiState.hasSearchBox() =
    body == ListBody.Loading || body == ListBody.Rows || body == ListBody.NoResults || search.isNotBlank()

@Composable
private fun SearchBox(
    state: RecordListUiState,
    actions: RecordListActions,
) {
    Column(modifier = Modifier.padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.s)) {
        ZanaTextField(
            value = state.search,
            onValueChange = actions.onSearch,
            label = stringResource(R.string.records_list_search_label),
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.records_list_search_hint, state.label.lowercase()),
            trailingIcon =
                if (state.search.isBlank()) {
                    null
                } else {
                    {
                        ZanaIconButton(
                            icon = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.records_list_clear_search),
                            onClick = actions.onClearSearch,
                        )
                    }
                },
        )
        state.count?.let {
            Text(
                text = pluralStringResource(R.plurals.records_list_count, it, it),
                style = ZanaTheme.type.caption,
                color = ZanaTheme.colors.ink3,
                modifier = Modifier.padding(top = ZanaSpace.xs),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Rows(
    state: RecordListUiState,
    actions: RecordListActions,
) {
    val listState = rememberLazyListState()
    val lastVisible by remember { derivedStateOf { listState.lastVisibleIndex() } }
    LaunchedEffect(lastVisible, state.rows.size) {
        val last = lastVisible ?: return@LaunchedEffect
        if (last >= state.rows.size - LOOK_AHEAD) actions.onLoadMore()
    }
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = actions.onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(ZanaSpace.l),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
        ) {
            if (state.refreshFailed) {
                item(key = "refresh-failed") {
                    ZanaAlert(
                        title = stringResource(R.string.records_list_refresh_failed_title),
                        message = stringResource(R.string.records_list_refresh_failed_text),
                        tone = ZanaAlertTone.Warning,
                    )
                }
            }
            items(state.rows, key = RecordRow::name) { row ->
                ZanaRecordCard(
                    title = row.title,
                    lines = row.facts.map { it.label to it.shown.read() },
                    onClick = { actions.onOpen(row.name) },
                )
            }
            if (state.loadingMore) item(key = "loading-more") { PlaceholderRow(animated = zanaAnimationsEnabled()) }
            if (state.loadMoreFailed) {
                item(key = "more-failed") {
                    ZanaAlert(
                        title = stringResource(R.string.records_list_more_failed),
                        message = stringResource(R.string.records_list_more_failed_text),
                        tone = ZanaAlertTone.Warning,
                        action = {
                            ZanaButton(
                                label = stringResource(R.string.records_list_try_again),
                                onClick = actions.onLoadMore,
                                variant = ZanaButtonVariant.Secondary,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun Shown.read(): String =
    when (this) {
        is Shown.Text -> text
        is Shown.YesNo -> stringResource(if (yes) R.string.records_list_yes else R.string.records_list_no)
        is Shown.Image, Shown.Empty -> stringResource(R.string.records_list_empty_value)
    }

private const val LOOK_AHEAD = 3

private fun LazyListState.lastVisibleIndex(): Int? = layoutInfo.visibleItemsInfo.lastOrNull()?.index
