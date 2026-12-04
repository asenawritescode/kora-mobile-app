package com.kora.mobile.feature.records

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kora.mobile.R
import com.kora.mobile.data.SessionState
import com.kora.mobile.data.records.PageKind
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.design.components.ZanaEmptyKind
import com.kora.mobile.design.components.ZanaEmptyState
import com.kora.mobile.design.components.ZanaSkeleton
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.di.LocalAppContainer
import com.kora.mobile.feature.records.list.RecordListRoute
import com.kora.mobile.feature.states.LoadErrorPage
import com.kora.mobile.feature.states.NoAccessPage

/** What a page route turned out to be. */
private sealed interface PageLoad {
    data object Loading : PageLoad

    data class Open(
        val kind: PageKind,
    ) : PageLoad

    /** The Engine says there is no page here the phone can show. */
    data object NotYet : PageLoad

    data object Refused : PageLoad

    data object Failed : PageLoad
}

private fun RecordResult<PageKind>.toLoad(): PageLoad =
    when (this) {
        is RecordResult.Ok ->
            if (value is PageKind.List) PageLoad.Open(value) else PageLoad.NotYet
        RecordResult.NotFound -> PageLoad.NotYet
        is RecordResult.Refused -> PageLoad.Refused
        else -> PageLoad.Failed
    }

/**
 * The page at navigation route [route]: a plain list of a record type, or "Not on the phone yet" for a composed
 * page, a module page or anything the Engine does not describe. It is never blank. [onOpen] opens a record of a
 * type, [onNew] the form that creates one, [onBack] leaves the page.
 */
@Composable
fun RecordPageRoute(
    route: String,
    repository: RecordRepository,
    onOpen: (type: String, name: String) -> Unit,
    onNew: (type: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = LocalAppContainer.current
    val session by container.session.state.collectAsStateWithLifecycle()
    val signedIn = session as? SessionState.SignedIn ?: return
    var attempt by remember { mutableIntStateOf(0) }
    var load by remember { mutableStateOf<PageLoad>(PageLoad.Loading) }
    LaunchedEffect(signedIn.scope, route, attempt) {
        load = PageLoad.Loading
        load = repository.pageKind(signedIn.scope, route).toLoad()
    }
    Column(modifier.fillMaxSize()) {
        when (val shown = load) {
            PageLoad.Loading -> LoadingRows()
            is PageLoad.Open -> {
                val type = (shown.kind as PageKind.List).type
                RecordListRoute(
                    type = type,
                    repository = repository,
                    onOpen = { onOpen(type, it) },
                    onNew = { onNew(type) },
                    onBack = onBack,
                    showTopBar = false,
                )
            }
            PageLoad.NotYet ->
                ZanaEmptyState(
                    kind = ZanaEmptyKind.NoResults,
                    title = stringResource(R.string.records_page_not_yet_title),
                    text = stringResource(R.string.records_page_not_yet_text),
                    actionLabel = stringResource(R.string.records_page_not_yet_back),
                    onAction = onBack,
                )
            PageLoad.Refused ->
                NoAccessPage(
                    pageName = stringResource(R.string.records_page_not_yet_title),
                    signedInAs = signedIn.user.fullName.ifBlank { signedIn.user.name },
                    wayOutLabel = stringResource(R.string.records_page_not_yet_back),
                    onWayOut = onBack,
                )
            PageLoad.Failed ->
                LoadErrorPage(
                    code = stringResource(R.string.records_page_load_code),
                    onRetry = { attempt += 1 },
                )
        }
    }
}

@Composable
private fun LoadingRows() {
    val label = stringResource(R.string.records_page_loading)
    Column(
        modifier = Modifier.fillMaxWidth().padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        repeat(LOADING_ROWS) { ZanaSkeleton(label, Modifier.fillMaxWidth().height(ZanaSize.touch)) }
    }
}

private const val LOADING_ROWS = 4
