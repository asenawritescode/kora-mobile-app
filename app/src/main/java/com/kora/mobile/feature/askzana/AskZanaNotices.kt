package com.kora.mobile.feature.askzana

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.data.AskApproval
import com.kora.mobile.data.AskProblem
import com.kora.mobile.data.AskProblemKind
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.components.ZanaSkeleton
import com.kora.mobile.design.theme.ZanaBorder
import com.kora.mobile.design.theme.ZanaRadius
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.NavigationModel

@Composable
internal fun Working(animated: Boolean) {
    val label = stringResource(R.string.ask_zana_working)
    Column(verticalArrangement = Arrangement.spacedBy(ZanaSpace.s)) {
        Text(label, style = ZanaTheme.type.small, color = ZanaTheme.colors.ink3)
        ZanaSkeleton(label, Modifier.fillMaxWidth(NOTICE_SKELETON_SHORT).height(ZanaSpace.l), animated)
    }
}

@Composable
internal fun Approval(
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
internal fun Problem(problem: AskProblem) {
    val (title, tone) =
        when (problem.kind) {
            AskProblemKind.Offline -> R.string.ask_zana_problem_offline to ZanaAlertTone.Warning
            AskProblemKind.AiOff -> R.string.ask_zana_problem_off to ZanaAlertTone.Info
            AskProblemKind.BudgetUsedUp -> R.string.ask_zana_problem_budget to ZanaAlertTone.Warning
            AskProblemKind.Provider -> R.string.ask_zana_problem_provider to ZanaAlertTone.Danger
        }
    val kept = stringResource(R.string.ask_zana_problem_kept)
    Notice(stringResource(title), "${problem.message} $kept", tone, announce = true)
}

@Composable
internal fun Notice(
    title: String,
    message: String,
    tone: ZanaAlertTone,
    announce: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) = ZanaAlert(title = title, message = message, tone = tone, announce = announce, action = action)

@Composable
internal fun ApprovalFailed(message: String) =
    Notice(stringResource(R.string.ask_zana_approval_failed), message, ZanaAlertTone.Danger)

@Composable
internal fun Retry(onRetry: () -> Unit) =
    ZanaButton(stringResource(R.string.ask_zana_retry), onRetry, variant = ZanaButtonVariant.Secondary)

private const val NOTICE_SKELETON_SHORT = 0.6f
