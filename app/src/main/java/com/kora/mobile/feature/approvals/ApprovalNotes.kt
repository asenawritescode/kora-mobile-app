package com.kora.mobile.feature.approvals

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kora.mobile.R
import com.kora.mobile.design.components.ZanaAlert
import com.kora.mobile.design.components.ZanaAlertTone

/** The words of one note: the string ids of its title and text, and how loud it is. */
private class NoteWords(
    @StringRes val title: Int,
    @StringRes val text: Int,
    val tone: ZanaAlertTone,
)

@Composable
internal fun LoadNote(problem: LoadProblem) {
    val words =
        when (problem) {
            LoadProblem.NeedsConnection ->
                NoteWords(R.string.approvals_offline_title, R.string.approvals_offline_text, ZanaAlertTone.Warning)
            LoadProblem.Failed ->
                NoteWords(R.string.approvals_failed_title, R.string.approvals_failed_text, ZanaAlertTone.Danger)
            LoadProblem.NoAccess ->
                NoteWords(R.string.approvals_no_access_title, R.string.approvals_no_access_text, ZanaAlertTone.Danger)
        }
    ZanaAlert(title = stringResource(words.title), message = stringResource(words.text), tone = words.tone)
}

@Composable
internal fun AnswerNote(problem: AnswerProblem) {
    val words =
        when (problem) {
            AnswerProblem.NeedsConnection ->
                NoteWords(
                    R.string.approvals_answer_offline_title,
                    R.string.approvals_answer_offline_text,
                    ZanaAlertTone.Warning,
                )
            AnswerProblem.Changed ->
                NoteWords(
                    R.string.approvals_answer_changed_title,
                    R.string.approvals_answer_changed_text,
                    ZanaAlertTone.Warning,
                )
            AnswerProblem.NotAllowed ->
                NoteWords(
                    R.string.approvals_answer_refused_title,
                    R.string.approvals_answer_refused_text,
                    ZanaAlertTone.Danger,
                )
            AnswerProblem.Failed ->
                NoteWords(
                    R.string.approvals_answer_failed_title,
                    R.string.approvals_answer_failed_text,
                    ZanaAlertTone.Warning,
                )
        }
    ZanaAlert(
        title = stringResource(words.title),
        message = stringResource(words.text),
        tone = words.tone,
        announce = true,
    )
}
