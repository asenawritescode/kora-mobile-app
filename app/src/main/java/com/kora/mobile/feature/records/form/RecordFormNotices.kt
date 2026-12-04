package com.kora.mobile.feature.records.form

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone
import com.kora.mobile.design.components.ZanaButton
import com.kora.mobile.design.components.ZanaButtonVariant
import com.kora.mobile.design.theme.ZanaSpace
import com.kora.mobile.design.theme.ZanaTheme

@Composable
internal fun Notices(
    state: RecordFormUiState,
    actions: RecordFormActions,
) {
    val resources = LocalContext.current.resources
    if (!state.supported) {
        ZanaAlert(
            title = stringResource(R.string.records_form_unsupported_title),
            message = stringResource(R.string.records_form_unsupported_message),
            tone = ZanaAlertTone.Warning,
        )
    } else if (!state.allowed) {
        ZanaAlert(
            title = stringResource(R.string.records_form_no_write_title),
            message = stringResource(R.string.records_form_no_write_message),
        )
    }
    if (state.problemCount > 0) {
        val count = state.problemCount
        ZanaAlert(
            title = resources.getQuantityString(R.plurals.records_form_summary_title, count, count),
            message = stringResource(R.string.records_form_summary_message),
            tone = ZanaAlertTone.Danger,
            announce = true,
        )
    }
    state.general.forEach { ZanaAlert(title = it, message = "", tone = ZanaAlertTone.Danger, announce = true) }
    if (state.offline) {
        ZanaAlert(
            title = stringResource(R.string.records_form_offline_title),
            message = stringResource(R.string.records_form_offline_message),
            tone = ZanaAlertTone.Warning,
        )
    }
    state.notice?.let { NoticeAlert(it, actions) }
}

@Composable
private fun NoticeAlert(
    notice: FormNotice,
    actions: RecordFormActions,
) {
    when (notice) {
        FormNotice.Conflict ->
            ZanaAlert(
                title = stringResource(R.string.records_form_conflict_title),
                message = stringResource(R.string.records_form_conflict_message),
                tone = ZanaAlertTone.Warning,
                announce = true,
                action = {
                    ZanaButton(
                        label = stringResource(R.string.records_form_conflict_action),
                        onClick = actions.onReload,
                        variant = ZanaButtonVariant.Secondary,
                    )
                },
            )
        FormNotice.Refused ->
            ZanaAlert(
                title = stringResource(R.string.records_form_refused_title),
                message = stringResource(R.string.records_form_refused_message),
                tone = ZanaAlertTone.Danger,
                announce = true,
            )
        FormNotice.Failed ->
            ZanaAlert(
                title = stringResource(R.string.records_form_failed_title),
                message = stringResource(R.string.records_form_failed_message),
                tone = ZanaAlertTone.Danger,
                announce = true,
                action = {
                    ZanaButton(
                        label = stringResource(R.string.records_form_failed_action),
                        onClick = actions.onSave,
                        variant = ZanaButtonVariant.Secondary,
                    )
                },
            )
    }
}

@Composable
internal fun SaveBar(
    state: RecordFormUiState,
    onSave: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(ZanaTheme.colors.paper)
            .navigationBarsPadding()
            .padding(horizontal = ZanaSpace.l, vertical = ZanaSpace.m),
    ) {
        ZanaButton(
            label = stringResource(R.string.records_form_save),
            onClick = onSave,
            busy = state.saving,
            busyLabel = stringResource(R.string.records_form_saving),
            fullWidth = true,
            enabled = state.canSave || state.saving,
        )
    }
}
