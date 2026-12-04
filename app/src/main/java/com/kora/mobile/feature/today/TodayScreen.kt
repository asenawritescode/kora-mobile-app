package com.kora.mobile.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.kora.mobile.R
import com.kora.mobile.data.AttentionItem
import com.kora.mobile.design.components.ZanaBadge
import com.kora.mobile.design.components.ZanaBadgeTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaEmptyKind
import com.kora.mobile.design.components.ZanaEmptyState
import com.kora.mobile.design.components.zanaAnimationsEnabled
import com.kora.mobile.design.theme.ZanaSize
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.frame.EngineIcons
import com.kora.mobile.frame.ZanaTopBar

/**
 * The Today page: top app bar, a welcome line, then one scrolling column of the sections [state] has. A hidden
 * section is not drawn; a failed pages read shows one alert for the quick actions and apps together.
 */
@Composable
fun TodayScreen(
    state: TodayUiState,
    actions: TodayActions,
    modifier: Modifier = Modifier,
    topBarActions: @Composable RowScope.() -> Unit = {},
    animated: Boolean = zanaAnimationsEnabled(),
) {
    Column(modifier = modifier.fillMaxSize().background(ZanaTheme.colors.paper)) {
        ZanaTopBar(title = stringResource(R.string.today_title), actions = topBarActions)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = ZanaSpace.l),
            verticalArrangement = Arrangement.spacedBy(ZanaSpace.l),
        ) {
            Welcome(state.welcomeName)
            if (state.isEmptyWorkspace) {
                ZanaEmptyState(
                    kind = ZanaEmptyKind.NoAccess,
                    title = stringResource(R.string.today_empty_title),
                    text = stringResource(R.string.today_empty_text),
                    actionLabel = stringResource(R.string.today_check_again),
                    onAction = actions.onRefresh,
                    modifier = Modifier.padding(horizontal = ZanaSpace.l),
                )
            } else {
                AttentionSection(state.attention, actions, animated)
                PagesSections(state, actions, animated)
            }
        }
    }
}

@Composable
private fun Welcome(name: String?) {
    Text(
        text =
            if (name == null) {
                stringResource(R.string.today_welcome)
            } else {
                stringResource(R.string.today_welcome_name, name)
            },
        style = ZanaTheme.type.subheading,
        color = ZanaTheme.colors.ink,
        modifier = Modifier.padding(horizontal = ZanaSpace.l).padding(top = ZanaSpace.m),
    )
}

@Composable
private fun SectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = ZanaSpace.l),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        Text(
            text = title,
            style = ZanaTheme.type.caption,
            color = ZanaTheme.colors.ink3,
            modifier = Modifier.semantics { heading() },
        )
        badge?.let { ZanaBadge(text = it, tone = ZanaBadgeTone.Warning) }
    }
}

@Composable
private fun AttentionSection(
    section: SectionState<AttentionItem>,
    actions: TodayActions,
    animated: Boolean,
) {
    if (section == SectionState.Hidden) return
    val badge =
        (section as? SectionState.Items)?.let {
            if (it.more) {
                stringResource(R.string.today_attention_count_more, it.items.size)
            } else {
                it.items.size.toString()
            }
        }
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        SectionHeading(stringResource(R.string.today_attention_title), badge = badge)
        when (section) {
            is SectionState.Items ->
                section.items.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider(color = ZanaTheme.colors.lineFaint)
                    AttentionRow(item) { actions.onOpenRequest(item) }
                }
            SectionState.Empty ->
                ZanaEmptyState(
                    kind = ZanaEmptyKind.FirstUse,
                    title = stringResource(R.string.today_caught_up_title),
                    text = stringResource(R.string.today_caught_up_text),
                    actionLabel = stringResource(R.string.today_check_again),
                    onAction = actions.onRefresh,
                    modifier = Modifier.padding(horizontal = ZanaSpace.l),
                )
            SectionState.Failed ->
                FailedAlert(
                    title = stringResource(R.string.today_attention_failed_title),
                    text = stringResource(R.string.today_attention_failed_text),
                    onRetry = actions.onRetryAttention,
                )
            SectionState.Loading ->
                SkeletonRows(stringResource(R.string.today_attention_loading), ZanaSize.touch, animated)
            SectionState.Hidden -> Unit
        }
    }
}

/** Quick actions and Apps. The pages read behind both fails once, so both share one alert. */
@Composable
private fun PagesSections(
    state: TodayUiState,
    actions: TodayActions,
    animated: Boolean,
) {
    if (state.quickActions == SectionState.Failed || state.apps == SectionState.Failed) {
        FailedAlert(
            title = stringResource(R.string.today_pages_failed_title),
            text = stringResource(R.string.today_pages_failed_text),
            onRetry = actions.onRetryPages,
        )
        return
    }
    QuickActionsSection(state.quickActions, actions, animated)
    AppsSection(state.apps, actions)
}

@Composable
private fun QuickActionsSection(
    section: SectionState<QuickAction>,
    actions: TodayActions,
    animated: Boolean,
) {
    if (section == SectionState.Hidden) return
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        SectionHeading(stringResource(R.string.today_quick_actions_title))
        when (section) {
            is SectionState.Items ->
                Column(
                    modifier = Modifier.padding(horizontal = ZanaSpace.l),
                    verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
                ) {
                    section.items.forEachIndexed { index, action ->
                        ZanaButton(
                            label = action.label,
                            onClick = { actions.onOpenPage(action) },
                            variant = if (index == 0) ZanaButtonVariant.Primary else ZanaButtonVariant.Secondary,
                            icon = EngineIcons.symbol(action.icon),
                            fullWidth = true,
                        )
                    }
                }
            SectionState.Loading ->
                SkeletonRows(stringResource(R.string.today_pages_loading), ZanaSize.mainAction, animated)
            else -> Unit
        }
    }
}

@Composable
private fun AppsSection(
    section: SectionState<AppEntry>,
    actions: TodayActions,
) {
    if (section !is SectionState.Items) return
    Column {
        SectionHeading(stringResource(R.string.today_apps_title), modifier = Modifier.padding(bottom = ZanaSpace.xs))
        section.items.forEach { app -> AppRow(app) { actions.onOpenApp(app) } }
    }
}
