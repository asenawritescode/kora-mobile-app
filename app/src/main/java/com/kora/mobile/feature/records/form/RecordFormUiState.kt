package com.kora.mobile.feature.records.form

import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.records.FieldProblem
import com.kora.mobile.domain.records.FormRules
import com.kora.mobile.domain.records.RecordAccess
import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.domain.records.SaveFailure

/** Why a field has a sentence under it: a check made on the phone, or the Engine's own words. */
sealed interface FieldIssue {
    data class Checked(
        val problem: FieldProblem,
    ) : FieldIssue

    data class Said(
        val text: String,
    ) : FieldIssue
}

/** Whether the form could be opened. [Offline] and [Failed] can be tried again. */
enum class FormLoad { Loading, Ready, NotFound, Refused, Offline, Failed }

/** What the last save attempt left for the person to read; null means nothing to say. */
enum class FormNotice {
    /** Someone else changed the record: offer Reload. */
    Conflict,

    /** The Engine said this person may not save it. */
    Refused,

    /** The save did not go through and can be tried again (the same key is kept). */
    Failed,
}

/**
 * Everything the record form shows. [values] holds what is typed (see [FieldValues]); [issues], [tableIssues] and
 * [general] are what the checks and the Engine said about it. [refusedSaves] counts the saves that were blocked
 * or refused, so the page scrolls to the first problem each time, even when the problems are the same as before.
 * Immutable; the view model replaces it.
 */
data class RecordFormUiState(
    val load: FormLoad = FormLoad.Loading,
    val type: RecordType? = null,
    val childTypes: Map<String, RecordType> = emptyMap(),
    val recordName: String? = null,
    val values: Map<String, Any?> = emptyMap(),
    val linkLabels: Map<String, String> = emptyMap(),
    val issues: Map<String, FieldIssue> = emptyMap(),
    val tableIssues: Map<String, String> = emptyMap(),
    val general: List<String> = emptyList(),
    val notice: FormNotice? = null,
    val saving: Boolean = false,
    val offline: Boolean = false,
    val dirty: Boolean = false,
    val refusedSaves: Int = 0,
) {
    val isNew: Boolean get() = recordName == null

    /** The fields worth a line in the form: not hidden or off by `depends_on`, in the Engine's order. */
    val shownFields: List<FieldSchema>
        get() = type?.fields.orEmpty().filter { FormRules.visible(it, values) && showable(it) }

    private fun showable(field: FieldSchema): Boolean =
        FormRules.supported(field) || !FieldValues.isBlank(values[field.fieldname]) || field.reqd

    /** The form can be completed here: every required field has an editor on the phone. */
    val supported: Boolean get() = type?.let { FormRules.supported(it.fields) } ?: false

    /** The person may write, through the generic API, what they are looking at. */
    val allowed: Boolean
        get() {
            val current = type ?: return false
            val may = if (isNew) current.permissions.create else current.permissions.write
            return may && current.access is RecordAccess.Generic
        }

    val canSave: Boolean get() = load == FormLoad.Ready && supported && allowed && !offline && !saving

    /** How many fields need attention after a refused save, counting tables. */
    val problemCount: Int get() = issues.size + tableIssues.size

    /** The first field, in form order, that has a sentence: where the page scrolls to. */
    internal fun withoutProblems(): RecordFormUiState =
        copy(issues = emptyMap(), tableIssues = emptyMap(), general = emptyList())

    val firstProblem: String?
        get() =
            shownFields
                .map { it.fieldname }
                .firstOrNull { it in issues || it in tableIssues }
}

/** What a save attempt did to the state; the saved record's name leaves through the view model's event instead. */
internal fun RecordFormUiState.afterSave(
    result: RecordResult<*>,
    failure: SaveFailure?,
): RecordFormUiState {
    val settled = copy(saving = false, notice = null)
    return when (result) {
        is RecordResult.Ok -> settled.withoutProblems().copy(dirty = false)
        is RecordResult.Invalid ->
            settled.copy(
                refusedSaves = refusedSaves + 1,
                issues = failure?.byField.orEmpty().mapValues { (_, text) -> FieldIssue.Said(text) },
                tableIssues = failure?.byTable.orEmpty(),
                general = failure?.general.orEmpty(),
            )
        is RecordResult.Conflict -> settled.copy(notice = FormNotice.Conflict)
        is RecordResult.Refused -> settled.copy(notice = FormNotice.Refused)
        is RecordResult.Offline -> settled.copy(offline = true)
        is RecordResult.NotFound, is RecordResult.Failed -> settled.copy(notice = FormNotice.Failed)
    }
}
