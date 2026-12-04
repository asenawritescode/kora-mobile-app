package com.kora.mobile.feature.askzana

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kora.mobile.R
import com.kora.mobile.data.AskApproval
import com.kora.mobile.data.AskMessage
import com.kora.mobile.data.AskProblem
import com.kora.mobile.data.AskProblemKind
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaIconButton
import com.kora.mobile.design.components.ZanaSkeleton
import com.kora.mobile.design.components.ZanaTextArea
import com.kora.mobile.design.components.zanaAnimationsEnabled
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.NavigationModel

/** What the sheet's controls do. */
class AskZanaActions(
    val onDraft: (String) -> Unit,
    val onSend: () -> Unit,
    val onApprove: (String) -> Unit,
    val onCancel: (String) -> Unit,
    val onRetry: () -> Unit,
    val onClose: () -> Unit,
)

/** The full-height chat sheet: header with Close, the transcript, and the message box with Ask. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskZanaSheet(
    state: AskZanaUiState,
    actions: AskZanaActions,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.ask_zana_title)
    ModalBottomSheet(
        onDismissRequest = actions.onClose,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = ZanaRadius.sheet, topEnd = ZanaRadius.sheet),
        containerColor = ZanaTheme.colors.paper,
        contentColor = ZanaTheme.colors.ink,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = SCRIM_ALPHA),
        dragHandle = null,
    ) {
        AskZanaPanel(state, actions, Modifier.fillMaxHeight().semantics { paneTitle = title })
    }
}

private const val SCRIM_ALPHA = 0.35f

/** The sheet's content without the sheet, so it can be drawn and tested on its own. */
@Composable
internal fun AskZanaPanel(
    state: AskZanaUiState,
    actions: AskZanaActions,
    modifier: Modifier = Modifier,
    animated: Boolean = zanaAnimationsEnabled(),
) {
    Column(modifier.imePadding()) {
        Header(actions.onClose)
        HorizontalDivider(thickness = ZanaBorder.hairline, color = ZanaTheme.colors.line)
        Transcript(state, actions, animated, Modifier.weight(1f))
        Composer(state, actions)
    }
}

@Composable
private fun Header(onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = ZanaSpace.l, end = ZanaSpace.xs, top = ZanaSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = ZanaSpace.s)) {
            Text(stringResource(R.string.ask_zana_title), style = ZanaTheme.type.subheading, color = ZanaTheme.colors.ink)
            Text(stringResource(R.string.ask_zana_subtitle), style = ZanaTheme.type.small, color = ZanaTheme.colors.ink3)
        }
        ZanaIconButton(Icons.Filled.Close, stringResource(R.string.ask_zana_close), onClose)
    }
}

@Composable
private fun Transcript(
    state: AskZanaUiState,
    actions: AskZanaActions,
    animated: Boolean,
    modifier: Modifier,
) {
    val list = rememberLazyListState()
    val rows = state.messages.size + state.approvals.size + (if (state.sending != null) 2 else 0)
    LaunchedEffect(rows, state.problem) { if (rows > 0) list.animateScrollToItem((list.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = list,
        contentPadding = PaddingValues(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.m),
    ) {
        item { Status(state, animated, actions.onRetry) }
        items(state.messages) { Message(it) }
        state.sending?.let { text ->
            item { Message(AskMessage(true, text)) }
            item { Working(animated) }
        }
        items(state.approvals, key = { it.id }) { Approval(it, state.approving == it.id, actions) }
        state.approvalError?.let { item { Notice(stringResource(R.string.ask_zana_approval_failed), it, ZanaAlertTone.Danger) } }
        state.problem?.let { item { Problem(it) } }
        state.done?.let { item { Text(it, style = ZanaTheme.type.small, color = ZanaTheme.colors.ink3) } }
    }
}

@Composable
private fun Status(
    state: AskZanaUiState,
    animated: Boolean,
    onRetry: () -> Unit,
) {
    when {
        state.load == AskLoad.Loading -> {
            val label = stringResource(R.string.ask_zana_loading)
            Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
                ZanaSkeleton(label, Modifier.fillMaxWidth().height(ZanaSpace.xl), animated)
                ZanaSkeleton(label, Modifier.fillMaxWidth(SKELETON_SHORT).height(ZanaSpace.xl), animated)
            }
        }
        state.load == AskLoad.Failed ->
            Notice(
                stringResource(R.string.ask_zana_load_failed),
                state.loadError.orEmpty(),
                ZanaAlertTone.Danger,
                action = { ZanaButton(stringResource(R.string.ask_zana_retry), onRetry, variant = ZanaButtonVariant.Secondary) },
            )
        state.messages.isEmpty() && state.sending == null ->
            Text(stringResource(R.string.ask_zana_empty), style = ZanaTheme.type.body, color = ZanaTheme.colors.ink3)
    }
}

private const val SKELETON_SHORT = 0.6f
private const val BUBBLE_SHARE = 0.92f

@Composable
private fun Message(message: AskMessage) {
    val colors = ZanaTheme.colors
    val who = stringResource(if (message.fromUser) R.string.ask_zana_you else R.string.ask_zana_zana)
    if (message.fromUser) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                text = message.text,
                style = ZanaTheme.type.body,
                color = colors.paper,
                modifier =
                    Modifier
                        .fillMaxWidth(BUBBLE_SHARE)
                        .semantics { contentDescription = "$who: ${message.text}" }
                        .background(colors.ink, RoundedCornerShape(ZanaRadius.xl, ZanaRadius.xl, ZanaRadius.xs, ZanaRadius.xl))
                        .padding(horizontal = ZanaSpace.comfy, vertical = ZanaSpace.compact),
            )
        }
    } else {
        Text(replyText(message.text), style = ZanaTheme.type.body, color = colors.ink)
    }
}

@Composable
private fun Working(animated: Boolean) {
    val label = stringResource(R.string.ask_zana_working)
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        Text(label, style = ZanaTheme.type.small, color = ZanaTheme.colors.ink3)
        ZanaSkeleton(label, Modifier.fillMaxWidth(SKELETON_SHORT).height(ZanaSpace.l), animated)
    }
}

@Composable
private fun Approval(
    approval: AskApproval,
    busy: Boolean,
    actions: AskZanaActions,
) {
    val colors = ZanaTheme.colors
    val what = NavigationModel.humanize(approval.tool)
    Column(
        Modifier
            .fillMaxWidth()
            .border(ZanaBorder.hairline, colors.line2, RoundedCornerShape(ZanaRadius.card))
            .padding(ZanaSpace.l),
        verticalArrangement = Arrangement.spacedBy(ZanaSpace.s),
    ) {
        Text(stringResource(R.string.ask_zana_approval_title), style = ZanaTheme.type.bodyStrong, color = colors.ink)
        val text =
            approval.expiresAt?.let { stringResource(R.string.ask_zana_approval_expires, what, it) }
                ?: stringResource(R.string.ask_zana_approval_text, what)
        Text(text, style = ZanaTheme.type.small, color = colors.ink3)
        Row(horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
            ZanaButton(
                label = stringResource(R.string.ask_zana_approve),
                onClick = { actions.onApprove(approval.id) },
                modifier = Modifier.weight(1f),
                busy = busy,
                busyLabel = stringResource(R.string.ask_zana_approving),
            )
            ZanaButton(
                label = stringResource(R.string.ask_zana_cancel),
                onClick = { actions.onCancel(approval.id) },
                modifier = Modifier.weight(1f),
                variant = ZanaButtonVariant.Secondary,
            )
        }
    }
}

@Composable
private fun Problem(problem: AskProblem) {
    val (title, tone) =
        when (problem.kind) {
            AskProblemKind.Offline -> R.string.ask_zana_problem_offline to ZanaAlertTone.Warning
            AskProblemKind.AiOff -> R.string.ask_zana_problem_off to ZanaAlertTone.Info
            AskProblemKind.BudgetUsedUp -> R.string.ask_zana_problem_budget to ZanaAlertTone.Warning
            AskProblemKind.Provider -> R.string.ask_zana_problem_provider to ZanaAlertTone.Danger
        }
    Notice(stringResource(title), "${problem.message} ${stringResource(R.string.ask_zana_problem_kept)}", tone, announce = true)
}

@Composable
private fun Notice(
    title: String,
    message: String,
    tone: ZanaAlertTone,
    announce: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) = ZanaAlert(title = title, message = message, tone = tone, announce = announce, action = action)

@Composable
private fun Composer(
    state: AskZanaUiState,
    actions: AskZanaActions,
) {
    HorizontalDivider(thickness = ZanaBorder.hairline, color = ZanaTheme.colors.line)
    Row(
        Modifier.fillMaxWidth().padding(ZanaSpace.m),
        horizontalArrangement = Arrangement.spacedBy(ZanaSpace.s),
        verticalAlignment = Alignment.Bottom,
    ) {
        ZanaTextArea(
            value = state.draft,
            onValueChange = actions.onDraft,
            label = stringResource(R.string.ask_zana_message_label),
            modifier = Modifier.weight(1f),
            placeholder = stringResource(R.string.ask_zana_message_placeholder),
            minLines = 1,
            maxLines = COMPOSER_LINES,
        )
        ZanaButton(
            label = stringResource(R.string.ask_zana_send),
            onClick = actions.onSend,
            busy = state.sending != null,
            busyLabel = stringResource(R.string.ask_zana_sending),
            enabled = state.draft.isNotBlank() || state.sending != null,
        )
    }
}

private const val COMPOSER_LINES = 4
