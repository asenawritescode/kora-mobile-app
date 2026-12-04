package com.kora.mobile.feature.records.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaEmptyKind
import com.kora.mobile.design.components.ZanaEmptyState
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.components.ZanaLinkText
import com.kora.mobile.design.components.ZanaRecordCard
import com.kora.mobile.design.components.ZanaRecordLinks
import com.kora.mobile.design.components.zanaAnimationsEnabled
import com.kora.mobile.design.components.zanaPlaceholder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.records.Shown
import com.kora.mobile.feature.states.LoadErrorPage
import com.kora.mobile.feature.states.NoAccessPage
import com.kora.mobile.frame.ZanaTopBar

/**
 * One record: a top bar with Up and, when [RecordUiState.canEdit], Edit; then the record's title and its fields in
 * sections, child tables as rows. Every other [RecordUiState.body] is one page that says what happened.
 * [signedInAs] is named on the no-access page.
 */
@Composable
fun RecordScreen(
    state: RecordUiState,
    signedInAs: String,
    actions: RecordActions,
    modifier: Modifier = Modifier,
    animated: Boolean = zanaAnimationsEnabled(),
) {
    val typeLabel = state.typeLabel.ifBlank { stringResource(R.string.records_detail_title_fallback) }
    Column(modifier = modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
        ZanaTopBar(title = typeLabel, onBack = actions.onBack, actions = { EditAction(state.canEdit, actions.onEdit) })
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (state.body) {
                RecordBody.Loading -> Loading(animated)
                RecordBody.Loaded -> Loaded(state, actions)
                RecordBody.NotFound -> NotFound(actions)
                RecordBody.Refused ->
                    NoAccessPage(
                        pageName = state.typeLabel.ifBlank { stringResource(R.string.records_detail_this_record) },
                        signedInAs = signedInAs,
                        wayOutLabel = stringResource(R.string.records_detail_go_back),
                        onWayOut = actions.onBack,
                    )
                RecordBody.Offline -> Offline(actions)
                RecordBody.Failed ->
                    LoadErrorPage(stringResource(R.string.records_detail_load_error_code), actions.onRetry)
            }
        }
    }
}

@Composable
private fun RowScope.EditAction(
    canEdit: Boolean,
    onEdit: () -> Unit,
) {
    if (canEdit) {
        ZanaIconButton(
            icon = Icons.Outlined.Edit,
            contentDescription = stringResource(R.string.records_detail_edit),
            onClick = onEdit,
        )
    }
}

@Composable
private fun Loaded(
    state: RecordUiState,
    actions: RecordActions,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.l),
    ) {
        Text(
            text = state.heading,
            style = ZanaTheme.type.title,
            color = ZanaTheme.colors.ink,
            modifier = Modifier.semantics { heading() },
        )
        state.sections.forEach { Section(it, actions) }
    }
}

@Composable
private fun Section(
    section: RecordSection,
    actions: RecordActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.m)) {
        section.title?.let {
            Text(
                text = it.uppercase(),
                style = ZanaTheme.type.smallBold,
                color = ZanaTheme.colors.ink2,
                modifier = Modifier.semantics { heading() },
            )
        }
        section.items.forEach { item ->
            when (item) {
                is RecordItem.Fact -> Fact(item, actions.onOpenLink)
                is RecordItem.Rows -> ChildRows(item, actions.onOpenLink)
            }
        }
    }
}

@Composable
private fun Fact(
    item: RecordItem.Fact,
    onOpen: (RecordLink) -> Unit,
) {
    val link = item.link
    val text = item.fact.shown.read()
    // A linked value is its own button; the label above it is read first, so the pair is not merged.
    val merged = if (link == null) Modifier.semantics(mergeDescendants = true) {} else Modifier
    Column(modifier = Modifier.fillMaxWidth().then(merged)) {
        Text(text = item.fact.label, style = ZanaTheme.type.small, color = ZanaTheme.colors.ink3)
        if (link == null) {
            Text(text = text, style = ZanaTheme.type.body, color = ZanaTheme.colors.ink)
        } else {
            ZanaLinkText(
                text = text,
                onClick = { onOpen(link) },
                onClickLabel = stringResource(R.string.records_detail_open_link, item.fact.label),
            )
        }
    }
}

@Composable
private fun ChildRows(
    item: RecordItem.Rows,
    onOpen: (RecordLink) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        Text(text = item.label, style = ZanaTheme.type.smallStrong, color = ZanaTheme.colors.ink2)
        if (item.rows.isEmpty()) {
            Text(
                text = stringResource(R.string.records_detail_no_rows),
                style = ZanaTheme.type.small,
                color = ZanaTheme.colors.ink3,
            )
        }
        val resources = LocalContext.current.resources
        item.rows.forEachIndexed { index, row ->
            val links = item.links.getOrNull(index)
            ZanaRecordCard(
                title = row.title,
                lines = row.facts.map { it.label to it.shown.read() },
                onClick = null,
                links =
                    links?.takeIf { it.title != null || it.facts.isNotEmpty() }?.let {
                        ZanaRecordLinks(
                            labelOf = { text -> resources.getString(R.string.records_detail_open_link, text) },
                            title = it.title?.let { link -> { onOpen(link) } },
                            lines = it.facts.mapValues { (_, link) -> { onOpen(link) } },
                        )
                    },
            )
        }
    }
}

@Composable
private fun Shown.read(): String =
    when (this) {
        is Shown.Text -> text
        is Shown.YesNo -> stringResource(if (yes) R.string.records_detail_yes else R.string.records_detail_no)
        is Shown.Image -> path.substringAfterLast('/')
        Shown.Empty -> stringResource(R.string.records_detail_empty_value)
    }

@Composable
private fun Loading(animated: Boolean) {
    val label = stringResource(R.string.records_detail_loading)
    Column(
        modifier = Modifier.fillMaxSize().padding(ZanaSpace.l).semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        repeat(LOADING_BARS) { index ->
            val height = if (index == 0) HEADING_HEIGHT else BAR_HEIGHT
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(height)
                        .zanaPlaceholder(RoundedCornerShape(ZanaRadius.sm), animated),
            )
        }
    }
}

@Composable
private fun NotFound(actions: RecordActions) {
    ZanaEmptyState(
        kind = ZanaEmptyKind.NoResults,
        title = stringResource(R.string.records_detail_not_found_title),
        text = stringResource(R.string.records_detail_not_found_text),
        actionLabel = stringResource(R.string.records_detail_go_back),
        onAction = actions.onBack,
        modifier = Modifier.padding(ZanaSpace.l),
    )
}

@Composable
private fun Offline(actions: RecordActions) {
    Column(modifier = Modifier.padding(ZanaSpace.l)) {
        ZanaAlert(
            title = stringResource(R.string.records_detail_offline_title),
            message = stringResource(R.string.records_detail_offline_text),
            tone = ZanaAlertTone.Warning,
            action = {
                ZanaButton(
                    label = stringResource(R.string.records_detail_try_again),
                    onClick = actions.onRetry,
                    variant = ZanaButtonVariant.Secondary,
                )
            },
        )
    }
}

private const val LOADING_BARS = 6
private val HEADING_HEIGHT = 32.dp
private val BAR_HEIGHT = 48.dp
